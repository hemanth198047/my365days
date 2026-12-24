package com.my365days.views;

import com.my365days.core.*;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.*;
import org.springframework.web.bind.annotation.*;

/** Weekly and monthly series for the insights dashboard. Everything is derived from recorded data. */
@RestController
@RequestMapping("/api/analytics")
public class TrendsController {
    private final Db db;
    private final Current current;

    TrendsController(Db db, Current current) {
        this.db = db;
        this.current = current;
    }

    @GetMapping("/trends")
    public Map<String, Object> trends(@RequestParam LocalDate from, @RequestParam LocalDate to,
                                      @RequestParam(required = false) String category, @RequestParam(required = false) String stream) {
        if (to.isBefore(from) || ChronoUnit.DAYS.between(from, to) > 731) throw ApiException.bad("Choose up to two years");
        UUID ws = current.workspace();
        String cat = category == null || category.isBlank() ? null : category;
        String in = stream == null || stream.isBlank() ? null : stream;
        LocalDate today = LocalDate.now(ZoneId.of((String) db.one("select timezone from app_user where id = ?", current.user()).get("timezone")));
        var weeks = db.rows("""
                with w as (select generate_series(date_trunc('week', ?::date), ?::date, interval '7 days')::date as week),
                b as (select date_trunc('week', day)::date as week,
                        count(*) filter (where status is not null)::int as recorded,
                        (count(*) filter (where status = 'COMPLETE') + 0.5 * count(*) filter (where status = 'PARTIAL'))::float8 as done,
                        coalesce(sum(end_min - start_min) filter (where lower(category) ~ 'learn|study' and status in ('COMPLETE','PARTIAL')), 0)::int as learn
                      from time_block where workspace_id = ? and day between ? and ? and (?::text is null or category = ?) group by 1),
                f as (select date_trunc('week', started_at)::date as week,
                        (sum(greatest(0, extract(epoch from ended_at - started_at) - paused_seconds)) / 60)::int as focus
                      from focus_session where workspace_id = ? and ended_at is not null and started_at >= ? group by 1),
                s as (select date_trunc('week', day)::date as week, round(avg(sleep_hours), 1)::float8 as sleep
                      from daily_plan where workspace_id = ? and day between ? and ? and sleep_hours is not null group by 1)
                select w.week, case when b.recorded > 0 then round(100 * b.done / b.recorded)::int end as execution,
                       coalesce(f.focus, 0) as focus_min, coalesce(b.learn, 0) as learn_min, s.sleep
                from w left join b using (week) left join f using (week) left join s using (week) order by 1""",
                from, to, ws, from, to, cat, cat, ws, from.atStartOfDay().toInstant(java.time.ZoneOffset.UTC), ws, from, to);
        var money = db.rows("""
                select to_char(day, 'YYYY-MM') as month,
                  coalesce(sum(amount) filter (where type = 'REVENUE'), 0) as revenue,
                  coalesce(sum(amount) filter (where type = 'EXPENSE'), 0) as expense
                from financial_entry where workspace_id = ? and day between ? and ? and (?::text is null or stream = ?)
                group by 1 order by 1""", ws, from, to, in, in);
        var goals = db.one("""
                select count(*) filter (where status not in ('ACHIEVED','CANCELLED'))::int as open,
                       count(*) filter (where status = 'ACHIEVED')::int as achieved,
                       round(avg(progress) filter (where status <> 'CANCELLED'))::int as progress
                from goal where workspace_id = ? and (?::text is null or category = ?)""", ws, cat, cat);
        var deadlines = db.rows("""
                select 'Goal' as kind, title, due_date as day from goal
                  where workspace_id = ? and due_date between ? and ? and status not in ('ACHIEVED','CANCELLED') and (?::text is null or category = ?)
                union all select 'Task', title, due_date from task
                  where workspace_id = ? and due_date between ? and ? and status not in ('DONE','CANCELLED') and (?::text is null or category = ?)
                order by day limit 20""", ws, today, today.plusDays(30), cat, cat, ws, today, today.plusDays(30), cat, cat);
        var neglected = db.rows("""
                select title, progress, due_date as day from goal g
                where workspace_id = ? and status not in ('ACHIEVED','CANCELLED','PAUSED') and (?::text is null or category = ?)
                  and (start_date is null or start_date <= ?)
                  and updated_at < now() - interval '30 days'
                  and not exists (select 1 from task t where t.goal_id = g.id and t.updated_at >= now() - interval '30 days')
                order by priority, due_date limit 10""", ws, cat, cat, today);
        var categories = db.rows("""
                select distinct category from (select category from goal where workspace_id = ? union select category from task where workspace_id = ?
                  union select category from time_block where workspace_id = ?) c where category is not null and category <> '' order by 1 limit 60""", ws, ws, ws)
                .stream().map(r -> r.get("category")).toList();
        var streams = db.rows("select distinct stream from financial_entry where workspace_id = ? order by 1", ws).stream().map(r -> r.get("stream")).toList();
        return Map.of("weeks", weeks, "money", money, "goals", goals, "deadlines", deadlines, "neglected", neglected,
                "categories", categories, "streams", streams);
    }
}
