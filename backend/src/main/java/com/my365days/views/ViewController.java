package com.my365days.views;

import com.my365days.core.*;
import com.my365days.planner.DayService;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.*;
import org.springframework.web.bind.annotation.*;

/** Read-only views across several days: ranges, scores and search. */
@RestController
@RequestMapping("/api")
public class ViewController {
    private final Db db;
    private final Current current;
    private final DayService days;

    ViewController(Db db, Current current, DayService days) {
        this.db = db;
        this.current = current;
        this.days = days;
    }

    @GetMapping("/schedule")
    public List<Map<String, Object>> schedule(@RequestParam LocalDate from, @RequestParam LocalDate to) {
        if (to.isBefore(from) || ChronoUnit.DAYS.between(from, to) > 41) throw ApiException.bad("Choose up to six weeks");
        UUID ws = current.workspace();
        List<Map<String, Object>> out = new ArrayList<>();
        for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1))
            out.add(Map.of("day", d, "blocks", days.blocks(ws, d)));
        return out;
    }

    /** Separate scores for the last 28 days. A score is null when nothing has been recorded for it. */
    @GetMapping("/scores")
    public List<Map<String, Object>> scores() {
        UUID ws = current.workspace();
        LocalDate today = LocalDate.now(ZoneId.of((String) db.one("select timezone from app_user where id = ?", current.user()).get("timezone")));
        LocalDate from = today.minusDays(27);
        var blocks = db.one("""
                select count(*) filter (where status is not null)::int as recorded,
                       (count(*) filter (where status = 'COMPLETE') + 0.5 * count(*) filter (where status = 'PARTIAL'))::float8 as done,
                       count(*) filter (where lower(category) ~ 'learn|study')::int as learn_planned,
                       (count(*) filter (where lower(category) ~ 'learn|study' and status = 'COMPLETE')
                         + 0.5 * count(*) filter (where lower(category) ~ 'learn|study' and status = 'PARTIAL'))::float8 as learn_done
                from time_block where workspace_id = ? and day between ? and ?""", ws, from, today);
        int active = (Integer) db.one("""
                select count(*)::int as n from (
                  select day from time_block where workspace_id = ? and status is not null and day between ? and ?
                  union select day from daily_plan where workspace_id = ? and status is not null and day between ? and ?) d""",
                ws, from, today, ws, from, today).get("n");
        var focus = db.one("""
                select count(*)::int as n, count(*) filter (where completed)::int as done from focus_session
                where workspace_id = ? and ended_at is not null and started_at >= ?""", ws, from.atStartOfDay().toInstant(java.time.ZoneOffset.UTC));
        var goals = db.one("select avg(progress)::float8 as p from goal where workspace_id = ? and status not in ('ACHIEVED','CANCELLED')", ws);
        var sleep = db.one("""
                select count(*)::int as n, count(*) filter (where sleep_hours >= 7)::int as good from daily_plan
                where workspace_id = ? and sleep_hours is not null and day between ? and ?""", ws, from, today);
        // Days marked as rest or leave are not held against consistency.
        int off = (Integer) db.one("select count(*)::int as n from daily_plan where workspace_id = ? and status = 'REST' and day between ? and ?",
                ws, from, today).get("n");
        var all = List.of(
                score("Execution", ratio(((Number) blocks.get("done")).doubleValue(), (Integer) blocks.get("recorded")),
                        "Completed blocks (partial counts half) out of those you recorded"),
                score("Consistency", active == 0 ? null : ratio(active, Math.max(1, 28 - off)), "Days with something recorded, out of the last 28, not counting rest days"),
                score("Focus", ratio((Integer) focus.get("done"), (Integer) focus.get("n")), "Focus sessions finished as completed"),
                score("Learning", ratio(((Number) blocks.get("learnDone")).doubleValue(), (Integer) blocks.get("learnPlanned")),
                        "Learning blocks done out of those on saved days"),
                score("Goal progress", goals.get("p") == null ? null : (int) Math.round(((Number) goals.get("p")).doubleValue()),
                        "Average progress of your open goals"),
                score("Rest and balance", ratio((Integer) sleep.get("good"), (Integer) sleep.get("n")),
                        "Logged nights with at least 7 hours of sleep"));
        var chosen = db.rows("select name, shown, target from score_setting where workspace_id = ?", ws);
        for (var s : all) chosen.stream().filter(c -> c.get("name").equals(s.get("name"))).findFirst().ifPresent(c -> {
            s.put("shown", c.get("shown"));
            s.put("target", c.get("target"));
        });
        return all;
    }

    public record ScoreSetting(@jakarta.validation.constraints.Pattern(regexp = "Execution|Consistency|Focus|Learning|Goal progress|Rest and balance") String name,
                               boolean shown, @jakarta.validation.constraints.Min(1) @jakarta.validation.constraints.Max(100) Integer target) {}

    @PutMapping("/scores")
    public void setting(@jakarta.validation.Valid @RequestBody ScoreSetting s) {
        db.update("""
                insert into score_setting(workspace_id, name, shown, target) values (?,?,?,?)
                on conflict (workspace_id, name) do update set shown = excluded.shown, target = excluded.target""",
                current.workspace(), s.name(), s.shown(), s.target());
    }

    static Integer ratio(double part, double whole) {
        return whole <= 0 ? null : (int) Math.round(100 * Math.min(1, part / whole));
    }

    private static Map<String, Object> score(String name, Integer value, String basis) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("name", name);
        m.put("value", value);
        m.put("basis", basis);
        m.put("shown", true);
        m.put("target", null);
        return m;
    }

    /** One row per month across several years. */
    @GetMapping("/years")
    public List<Map<String, Object>> years(@RequestParam int from, @RequestParam(defaultValue = "5") int count) {
        if (from < 1970 || from > 2200 || count < 1 || count > 10) throw ApiException.bad("Choose up to ten years");
        UUID ws = current.workspace();
        return db.rows("""
                with months as (select generate_series(make_date(?, 1, 1), make_date(?, 12, 1), interval '1 month')::date as m)
                select extract(year from m)::int as year, extract(month from m)::int as month,
                  (select count(*)::int from planned_day p where p.workspace_id = ? and date_trunc('month', p.day) = m) as saved_days,
                  (select count(*)::int from time_block b where b.workspace_id = ? and b.status = 'COMPLETE' and date_trunc('month', b.day) = m) as done,
                  (select count(*)::int from goal g where g.workspace_id = ? and date_trunc('month', g.due_date) = m) as goals_due
                from months order by 1, 2""", from, from + count - 1, ws, ws, ws);
    }

    @GetMapping("/search")
    public List<Map<String, Object>> search(@RequestParam String q) {
        String term = q.trim();
        if (term.length() < 2 || term.length() > 80) return List.of();
        String like = "%" + term.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
        UUID ws = current.workspace();
        return db.rows("""
                select 'goal' as kind, title, due_date as day from goal where workspace_id = ? and title ilike ?
                union all select 'task', title, due_date from task where workspace_id = ? and title ilike ?
                union all select 'schedule', left(activity, 200), day from time_block where workspace_id = ? and activity ilike ?
                union all select type, data->>'name', day from module_record where workspace_id = ? and data->>'name' ilike ?
                limit 100""", ws, like, ws, like, ws, like, ws, like);
    }
}
