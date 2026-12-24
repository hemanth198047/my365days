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
}
