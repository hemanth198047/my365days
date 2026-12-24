package com.my365days.views;

import com.my365days.core.*;
import com.my365days.planner.DayService;
import java.time.*;
import java.util.*;
import org.springframework.web.bind.annotation.*;

/** The coach's common questions answered from the records themselves, so they work with no AI provider. */
@RestController
@RequestMapping("/api/coach")
public class CommandController {
    private final Db db;
    private final Current current;
    private final DayService days;

    CommandController(Db db, Current current, DayService days) {
        this.db = db;
        this.current = current;
        this.days = days;
    }

    @GetMapping("/{command}")
    public Map<String, Object> run(@PathVariable String command) {
        UUID ws = current.workspace();
        ZonedDateTime now = ZonedDateTime.now(ZoneId.of((String) db.one("select timezone from app_user where id = ?", current.user()).get("timezone")));
        LocalDate today = now.toLocalDate();
        int min = now.getHour() * 60 + now.getMinute();
        List<String> lines = new ArrayList<>();
        switch (command) {
            case "today" -> {
                db.find("select primary_priority from daily_plan where workspace_id = ? and day = ? and primary_priority is not null", ws, today)
                        .ifPresent(r -> lines.add("Priority: " + r.get("primaryPriority")));
                days.blocks(ws, today).stream().filter(b -> (Integer) b.get("endMin") > min && b.get("status") == null && !sleep(b)).limit(8)
                        .forEach(b -> lines.add(clock((Integer) b.get("startMin")) + "  " + b.get("activity")));
                tasks(ws, today, 480, 5).forEach(t -> lines.add("Due: " + t.get("title")));
            }
            case "next" -> {
                days.blocks(ws, today).stream().filter(b -> (Integer) b.get("startMin") <= min && (Integer) b.get("endMin") > min).findFirst()
                        .ifPresent(b -> lines.add("On your plan now: " + b.get("activity")));
                tasks(ws, today.plusDays(7), 30, 3).forEach(t -> lines.add("Fits in 30 minutes: " + t.get("title")));
            }
            case "neglected" -> db.rows("""
                    select title, progress from goal g where workspace_id = ? and status not in ('ACHIEVED','CANCELLED','PAUSED')
                      and updated_at < now() - interval '30 days'
                      and not exists (select 1 from task t where t.goal_id = g.id and t.updated_at >= now() - interval '30 days')
                    order by priority limit 10""", ws).forEach(g -> lines.add(g.get("title") + " (" + g.get("progress") + "%)"));
            case "lighter" -> {
                lines.add("Keep sleep and meals. Do one important thing and let the rest wait.");
                tasks(ws, today, 480, 1).forEach(t -> lines.add("The one thing: " + t.get("title")));
                lines.add("Use Replan to move the rest to another day. Nothing moves until you approve it.");
            }
            case "week" -> {
                var b = db.one("""
                        select count(status)::int as recorded, count(*) filter (where status = 'COMPLETE')::int as done,
                               count(*) filter (where status = 'SKIPPED')::int as skipped
                        from time_block where workspace_id = ? and day between ? and ?""", ws, today.minusDays(6), today);
                lines.add("Last 7 days: " + b.get("done") + " of " + b.get("recorded") + " recorded blocks completed, " + b.get("skipped") + " skipped.");
                db.rows("select title from task where workspace_id = ? and status = 'DONE' and updated_at >= now() - interval '7 days' limit 10", ws)
                        .forEach(t -> lines.add("Finished: " + t.get("title")));
                tasks(ws, today.plusDays(7), 480, 5).forEach(t -> lines.add("Coming: " + t.get("title")));
            }
            default -> throw ApiException.notFound("No such command");
        }
        if (lines.isEmpty()) lines.add("Nothing recorded to answer this yet.");
        return Map.of("lines", lines);
    }

    private List<Map<String, Object>> tasks(UUID ws, LocalDate dueBy, int maxMinutes, int limit) {
        return db.rows("""
                select title from task where workspace_id = ? and status in ('TODO','IN_PROGRESS') and (due_date is null or due_date <= ?)
                  and coalesce(estimate_min, 30) <= ? order by due_date nulls last, priority limit ?""", ws, dueBy, maxMinutes, limit);
    }

    private static boolean sleep(Map<String, Object> b) {
        return ((String) b.get("category")).toLowerCase(Locale.ROOT).startsWith("sleep");
    }

    private static String clock(int min) {
        return "%02d:%02d".formatted(min / 60 % 24, min % 60);
    }
}
