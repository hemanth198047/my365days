package com.my365days.workbook;

import com.my365days.core.Db;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Saves a parsed workbook. Importing the same file twice adds nothing, and recorded actuals or hand-edited days
 * are never overwritten.
 */
@Service
public class ImportService {
    private final Db db;
    private final JdbcTemplate jdbc;

    ImportService(Db db, JdbcTemplate jdbc) {
        this.db = db;
        this.jdbc = jdbc;
    }

    @Transactional
    public Map<String, Object> save(UUID user, UUID ws, PlanData p) {
        Map<String, Integer> added = new LinkedHashMap<>();
        List<String> notes = new ArrayList<>();
        goals(ws, p, added);
        days(ws, p, added);
        hours(ws, p, added, notes);
        weeks(ws, p, added);
        routines(ws, p, added);
        steps(ws, p, added);
        if (p.target != null)
            added.put("incomeTargets", db.update("""
                    insert into financial_target(workspace_id, year, stream, annual_amount, month_shares) values (?,?,?,?,?)
                    on conflict do nothing""", ws, p.year, p.target.stream(), p.target.amount(),
                    p.target.shares().stream().map(Object::toString).collect(Collectors.joining(","))));
        if (p.sleepStartMin != null)
            db.update("update profile set sleep_start_min = ?, sleep_end_min = ? where workspace_id = ? and is_primary", p.sleepStartMin, p.sleepEndMin, ws);
        if (p.timezone != null) db.update("update app_user set timezone = ? where id = ?", p.timezone, user);
        return Map.of("added", added, "notes", notes);
    }

    private void goals(UUID ws, PlanData p, Map<String, Integer> added) {
        int n = 0;
        for (var g : p.goals) {
            if (db.find("select 1 from goal where workspace_id = ? and level = ? and title = ? and start_date = ?", ws, g.level(), g.title(), g.start()).isPresent())
                continue;
            n += db.update("""
                    insert into goal(id, workspace_id, title, level, category, description, success_criteria, constraint_note,
                      actual_outcome, review_rhythm, start_date, due_date) values (?,?,?,?,?,?,?,?,?,?,?,?)""",
                    UUID.randomUUID(), ws, g.title(), g.level(), g.category(), g.description(), g.success(), g.constraint(),
                    g.actual(), g.rhythm(), g.start(), g.due());
        }
        added.put("goals", n);
    }

    private void days(UUID ws, PlanData p, Map<String, Integer> added) {
        int days = 0, money = 0;
        for (var d : p.days) {
            // Existing values win, so a re-import only fills gaps.
            days += db.update("""
                    insert into daily_plan(workspace_id, day, weekly_focus, primary_priority, side_action, family_focus, status,
                      sleep_hours, movement_min, customer_talks, notes) values (?,?,?,?,?,?,?,?,?,?,?) on conflict do nothing""",
                    ws, d.day(), d.weeklyFocus(), d.primary(), d.side(), d.family(), d.status(), d.sleepHours(),
                    d.movementMin(), d.customerTalks(), d.notes());
            for (var t : d.tracks())
                db.update("insert into daily_track(workspace_id, day, area, priority_text, planned_hours, actual_hours) values (?,?,?,?,?,?) on conflict do nothing",
                        ws, d.day(), t.area(), t.priority(), t.planned(), t.actual());
            money += entry(ws, d.day(), p.sideStream, "REVENUE", d.revenue());
            money += entry(ws, d.day(), p.sideStream, "EXPENSE", d.expense());
        }
        added.put("dailyPlans", days);
        added.put("moneyEntries", money);
    }

    private int entry(UUID ws, LocalDate day, String stream, String type, java.math.BigDecimal amount) {
        if (amount == null || amount.signum() == 0) return 0;
        if (db.find("select 1 from financial_entry where workspace_id = ? and day = ? and stream = ? and type = ? and source = 'IMPORT'", ws, day, stream, type).isPresent())
            return 0;
        return db.update("insert into financial_entry(id, workspace_id, day, stream, type, amount, source) values (?,?,?,?,?,?,'IMPORT')",
                UUID.randomUUID(), ws, day, stream, type, amount);
    }

    private void hours(UUID ws, PlanData p, Map<String, Integer> added, List<String> notes) {
        Set<Object> kept = db.rows("""
                select d.day from planned_day d where d.workspace_id = ? and exists (select 1 from time_block b
                  where b.workspace_id = d.workspace_id and b.day = d.day)""", ws)
                .stream().map(r -> r.get("day")).collect(Collectors.toSet());
        var byDay = p.hours.stream().filter(h -> !kept.contains(h.day()))
                .collect(Collectors.groupingBy(PlanData.Hour::day, TreeMap::new, Collectors.toList()));
        List<Object[]> rows = new ArrayList<>();
        byDay.forEach((day, hours) -> {
            db.update("insert into planned_day(workspace_id, day) values (?,?) on conflict do nothing", ws, day);
            for (var h : hours)
                rows.add(new Object[]{UUID.randomUUID(), ws, day, h.startMin(), h.endMin(), h.category(), h.activity(), h.status(), h.note()});
        });
        jdbc.batchUpdate("""
                insert into time_block(id, workspace_id, day, start_min, end_min, category, activity, status, actual_note, source)
                values (?,?,?,?,?,?,?,?,?,'IMPORT')""", rows);
        added.put("hourBlocks", rows.size());
        long skipped = p.hours.stream().map(PlanData.Hour::day).distinct().filter(kept::contains).count();
        if (skipped > 0) notes.add(skipped + " days already had a saved schedule and were left unchanged.");
    }

    private void weeks(UUID ws, PlanData p, Map<String, Integer> added) {
        int n = 0;
        for (var w : p.weeks)
            n += db.update("insert into weekly_review(workspace_id, week_start, priority, to_finish, happened, adjustment) values (?,?,?,?,?,?) on conflict do nothing",
                    ws, w.start(), w.priority(), w.toFinish(), w.happened(), w.adjustment());
        added.put("weeklyReviews", n);
    }

    /** A routine that differs from an existing one of the same name is saved beside it, never over it. */
    private void routines(UUID ws, PlanData p, Map<String, Integer> added) {
        int n = 0;
        for (var r : p.routines) {
            String name = r.name();
            for (int attempt = 0; attempt < 10; attempt++, name = r.name() + " (imported" + (attempt > 1 ? " " + attempt : "") + ")") {
                var existing = db.find("select id from routine where workspace_id = ? and name = ? and variant = ?", ws, name, r.variant());
                if (existing.isEmpty()) {
                    UUID id = UUID.randomUUID();
                    db.update("insert into routine(id, workspace_id, name, variant, weekdays) values (?,?,?,?,?)",
                            id, ws, name, r.variant(), r.variant().equalsIgnoreCase("Weekend") ? 96 : 31);
                    for (var b : r.blocks())
                        db.update("insert into routine_block(id, routine_id, start_min, end_min, category, activity) values (?,?,?,?,?,?)",
                                UUID.randomUUID(), id, b.startMin(), b.endMin(), b.category(), b.activity());
                    n++;
                    break;
                }
                var blocks = db.rows("select start_min, end_min, category, activity from routine_block where routine_id = ? order by start_min", existing.get().get("id"))
                        .stream().map(x -> new PlanData.RoutineBlock((Integer) x.get("startMin"), (Integer) x.get("endMin"),
                                (String) x.get("category"), (String) x.get("activity"))).toList();
                if (blocks.equals(r.blocks())) break;
            }
        }
        added.put("routines", n);
    }

    private void steps(UUID ws, PlanData p, Map<String, Integer> added) {
        if (p.steps.isEmpty()) return;
        var existing = db.rows("select start_second, end_second, routine, own_action from focus_step where workspace_id = ? order by start_second", ws)
                .stream().map(x -> new PlanData.Step((Integer) x.get("startSecond"), (Integer) x.get("endSecond"),
                        (String) x.get("routine"), (String) x.get("ownAction"))).toList();
        if (existing.equals(p.steps)) {
            added.put("focusSteps", 0);
            return;
        }
        db.update("delete from focus_step where workspace_id = ?", ws);
        for (var s : p.steps)
            db.update("insert into focus_step(workspace_id, start_second, end_second, routine, own_action) values (?,?,?,?,?) on conflict do nothing",
                    ws, s.startSecond(), s.endSecond(), s.routine(), s.own());
        added.put("focusSteps", p.steps.size());
    }
}
