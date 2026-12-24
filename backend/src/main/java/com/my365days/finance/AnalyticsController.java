package com.my365days.finance;

import com.my365days.core.*;
import java.time.LocalDate;
import java.time.Year;
import java.util.*;
import org.springframework.web.bind.annotation.*;

/** The workbook Dashboard, computed by date rather than by fixed row ranges. */
@RestController
@RequestMapping("/api/analytics")
public class AnalyticsController {
    private final Db db;
    private final Current current;

    AnalyticsController(Db db, Current current) {
        this.db = db;
        this.current = current;
    }

    @GetMapping("/year/{year}")
    public Map<String, Object> year(@PathVariable int year) {
        if (year < 1900 || year > 2200) throw ApiException.bad("Year is out of range");
        UUID ws = current.workspace();
        LocalDate from = LocalDate.of(year, 1, 1), to = LocalDate.of(year, 12, 31);
        long days = Year.of(year).length();
        return Map.of(
                "calendar", Map.of("days", days, "months", 12, "hours", days * 24, "minutes", days * 1440, "seconds", days * 86400),
                "daysLogged", db.rows("""
                        select extract(month from day)::int as month, count(*)::int as days from daily_plan
                        where workspace_id = ? and status is not null and day between ? and ? group by 1 order by 1""", ws, from, to),
                "hours", db.rows("""
                        select extract(month from day)::int as month, area, coalesce(sum(planned_hours),0) as planned,
                               coalesce(sum(actual_hours),0) as actual from daily_track
                        where workspace_id = ? and day between ? and ? group by 1, 2 order by 1, 2""", ws, from, to),
                "money", db.rows("""
                        select extract(month from day)::int as month, stream,
                               coalesce(sum(amount) filter (where type='REVENUE'),0) as revenue,
                               coalesce(sum(amount) filter (where type='EXPENSE'),0) as expense,
                               coalesce(sum(amount) filter (where type='TAX'),0) as tax from financial_entry
                        where workspace_id = ? and day between ? and ? group by 1, 2 order by 1, 2""", ws, from, to));
    }

    /** One level per recorded day for the year calendar: 0 nothing done, 3 complete. Rest days are reported apart. */
    @GetMapping("/heatmap/{year}")
    public List<Map<String, Object>> heatmap(@PathVariable int year) {
        if (year < 1900 || year > 2200) throw ApiException.bad("Year is out of range");
        UUID ws = current.workspace();
        LocalDate from = LocalDate.of(year, 1, 1), to = LocalDate.of(year, 12, 31);
        return db.rows("""
                with blocks as (
                  select day, count(*) filter (where status = 'COMPLETE') + 0.5 * count(*) filter (where status = 'PARTIAL') as done,
                         count(*) filter (where status is not null) as recorded
                  from time_block where workspace_id = ? and day between ? and ? group by day),
                plans as (select day, status from daily_plan where workspace_id = ? and day between ? and ? and status is not null)
                select coalesce(p.day, b.day) as day, coalesce(p.status, '') as status,
                       case p.status when 'COMPLETE' then 3 when 'PARTIAL' then 2 when 'SKIPPED' then 0
                         else case when coalesce(b.recorded,0) = 0 then 0 else ceil(3.0 * b.done / b.recorded)::int end end as level
                from plans p full join (select * from blocks where recorded > 0) b on b.day = p.day order by 1""",
                ws, from, to, ws, from, to);
    }
}
