package com.my365days.review;

import com.my365days.core.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/weeks")
public class WeekController {
    public record Review(@Size(max = 1000) String priority, @Size(max = 2000) String toFinish,
                         @Size(max = 4000) String happened, @Size(max = 4000) String adjustment) {}
    public record Week(LocalDate start, LocalDate end) {}

    private final Db db;
    private final Current current;

    WeekController(Db db, Current current) {
        this.db = db;
        this.current = current;
    }

    /** Monday-based weeks clipped to the calendar year, as in the workbook. */
    public static List<Week> weeks(int year) {
        List<Week> out = new ArrayList<>();
        LocalDate day = LocalDate.of(year, 1, 1), last = LocalDate.of(year, 12, 31);
        while (!day.isAfter(last)) {
            LocalDate end = day.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY));
            if (end.isAfter(last)) end = last;
            out.add(new Week(day, end));
            day = end.plusDays(1);
        }
        return out;
    }

    @GetMapping("/{year}")
    public List<Map<String, Object>> list(@PathVariable @Min(1900) @Max(2200) int year) {
        UUID ws = current.workspace();
        LocalDate from = LocalDate.of(year, 1, 1), to = LocalDate.of(year, 12, 31);
        Map<Object, Map<String, Object>> reviews = new HashMap<>();
        db.rows("select * from weekly_review where workspace_id = ? and week_start between ? and ?", ws, from, to)
                .forEach(r -> reviews.put(r.get("weekStart"), r));
        var tracks = db.rows("select day, area, planned_hours, actual_hours from daily_track where workspace_id = ? and day between ? and ?", ws, from, to);
        var money = db.rows("select day, type, amount from financial_entry where workspace_id = ? and day between ? and ?", ws, from, to);
        return weeks(year).stream().map(w -> {
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("start", w.start());
            out.put("end", w.end());
            var r = reviews.getOrDefault(w.start(), Map.of());
            for (String k : List.of("priority", "toFinish", "happened", "adjustment")) out.put(k, r.get(k));
            Map<String, double[]> hours = new TreeMap<>();
            for (var t : tracks) {
                if (!within((LocalDate) t.get("day"), w)) continue;
                double[] h = hours.computeIfAbsent((String) t.get("area"), a -> new double[2]);
                h[0] += number(t.get("plannedHours"));
                h[1] += number(t.get("actualHours"));
            }
            out.put("hours", hours.entrySet().stream().map(e -> Map.of("area", e.getKey(), "planned", e.getValue()[0], "actual", e.getValue()[1])).toList());
            out.put("revenue", money.stream().filter(m -> within((LocalDate) m.get("day"), w) && "REVENUE".equals(m.get("type")))
                    .mapToDouble(m -> number(m.get("amount"))).sum());
            return out;
        }).toList();
    }

    @PutMapping("/review/{start}")
    public void save(@PathVariable LocalDate start, @Valid @RequestBody Review r) {
        if (weeks(start.getYear()).stream().noneMatch(w -> w.start().equals(start))) throw ApiException.bad("That date does not start a week");
        db.update("""
                insert into weekly_review(workspace_id, week_start, priority, to_finish, happened, adjustment) values (?,?,?,?,?,?)
                on conflict (workspace_id, week_start) do update set priority=excluded.priority, to_finish=excluded.to_finish,
                  happened=excluded.happened, adjustment=excluded.adjustment""",
                current.workspace(), start, r.priority(), r.toFinish(), r.happened(), r.adjustment());
    }

    private static boolean within(LocalDate d, Week w) {
        return !d.isBefore(w.start()) && !d.isAfter(w.end());
    }

    private static double number(Object o) {
        return o == null ? 0 : ((Number) o).doubleValue();
    }
}
