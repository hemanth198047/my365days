package com.my365days.planner;

import com.my365days.core.*;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;
import org.springframework.web.bind.annotation.*;

/** Deterministic checks for overlap, short sleep, long days, no wind-down and missing rest. */
@RestController
public class LoadController {
    private static final int LONG_DAY_MIN = 10 * 60;
    private static final int REST_DAY_WORK_MIN = 2 * 60;

    private final Db db;
    private final Current current;
    private final DayService days;

    LoadController(Db db, Current current, DayService days) {
        this.db = db;
        this.current = current;
        this.days = days;
    }

    @GetMapping("/api/analytics/load")
    public Map<String, Object> load(@RequestParam LocalDate from, @RequestParam LocalDate to) {
        long span = ChronoUnit.DAYS.between(from, to);
        if (span < 0 || span > 92) throw ApiException.bad("Choose a range of at most three months");
        UUID ws = current.workspace();
        double target = ((Number) db.one("select sleep_target_hours from profile where workspace_id = ? and is_primary", ws).get("sleepTargetHours")).doubleValue();
        List<Map<String, Object>> out = new ArrayList<>();
        int shortSleep = 0, longDays = 0, noWindDown = 0, overlaps = 0, streak = 0, longestStreak = 0;
        for (LocalDate day = from; !day.isAfter(to); day = day.plusDays(1)) {
            var blocks = days.blocks(ws, day);
            int sleep = 0, work = 0, lastWorkEnd = 0, end = 0;
            List<String> warnings = new ArrayList<>();
            for (var b : blocks) {
                int s = (Integer) b.get("startMin"), e = (Integer) b.get("endMin");
                String category = (String) b.get("category");
                if (s < end) {
                    warnings.add("Overlap: " + b.get("activity"));
                    overlaps++;
                }
                end = Math.max(end, e);
                if (Category.isSleep(category)) sleep += e - s;
                int w = Category.workMinutes(category, e - s);
                work += w;
                if (w > 0) lastWorkEnd = Math.max(lastWorkEnd, e);
            }
            if (!blocks.isEmpty()) {
                if (sleep < target * 60) {
                    warnings.add("Sleep is %.1f h, below your %.1f h target".formatted(sleep / 60.0, target));
                    shortSleep++;
                }
                if (work > LONG_DAY_MIN) {
                    warnings.add("%.1f h of work and study".formatted(work / 60.0));
                    longDays++;
                }
                if (lastWorkEnd >= 1440) {
                    warnings.add("Work runs to midnight with no time to wind down before sleep");
                    noWindDown++;
                }
            }
            streak = work > REST_DAY_WORK_MIN ? streak + 1 : 0;
            longestStreak = Math.max(longestStreak, streak);
            out.add(Map.of("day", day, "sleepMin", sleep, "workMin", work, "warnings", warnings));
        }
        List<String> summary = new ArrayList<>();
        int total = out.stream().mapToInt(d -> (Integer) d.get("workMin")).sum();
        double perWeek = total / 60.0 * 7 / (span + 1);
        if (shortSleep > 0) summary.add(shortSleep + " days fall short of your sleep target. Protect sleep and move or drop work instead.");
        if (longDays > 0) summary.add(longDays + " days have more than 10 hours of work and study.");
        if (noWindDown > 0) summary.add(noWindDown + " days have work ending at midnight. Finish 30 to 60 minutes earlier.");
        if (longestStreak >= 7) summary.add(longestStreak + " days in a row without a rest day. Keep at least one light day each week.");
        if (perWeek > 60) summary.add("About %.0f hours of work and study a week. This is unlikely to be sustainable.".formatted(perWeek));
        if (overlaps > 0) summary.add(overlaps + " overlapping blocks.");
        return Map.of("days", out, "summary", summary, "workHoursPerWeek", Math.round(perWeek * 10) / 10.0);
    }
}
