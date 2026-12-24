package com.my365days.planner;

import com.my365days.core.*;
import java.time.LocalDate;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Builds a day's timeline: stored blocks when the day was edited or imported, otherwise the active routine. */
@Service
public class DayService {
    private final Db db;

    public DayService(Db db) {
        this.db = db;
    }

    public boolean stored(UUID ws, LocalDate day) {
        return db.find("select 1 from planned_day where workspace_id = ? and day = ?", ws, day).isPresent();
    }

    public List<Map<String, Object>> blocks(UUID ws, LocalDate day) {
        if (stored(ws, day))
            return db.rows("""
                    select id, day, start_min, end_min, category, activity, status, actual_note, actual_min, locked, source, task_id
                    from time_block where workspace_id = ? and day = ? order by start_min, end_min""", ws, day);
        var override = override(ws, day);
        String select = "select b.id, b.start_min, b.end_min, b.category, b.activity, 'PREVIEW' as source, false as locked "
                + "from routine r join routine_block b on b.routine_id = r.id ";
        if (override.isPresent()) return db.rows(select + "where r.id = ? order by b.start_min", override.get());
        return db.rows(select + "where r.workspace_id = ? and r.active and (r.weekdays & ?) <> 0 order by b.start_min", ws, bit(day));
    }

    /** A one-off routine chosen for a single date, for example a holiday or an exam day. */
    private Optional<Object> override(UUID ws, LocalDate day) {
        return db.find("select routine_id from routine_override where workspace_id = ? and day = ?", ws, day).map(r -> r.get("routineId"));
    }

    /** Persists a computed day so it can be edited without changing the routine. */
    @Transactional
    public void materialize(UUID ws, LocalDate day) {
        if (db.update("insert into planned_day(workspace_id, day) values (?,?) on conflict do nothing", ws, day) == 0) return;
        var override = override(ws, day);
        String insert = "insert into time_block(id, workspace_id, day, start_min, end_min, category, activity, source) "
                + "select gen_random_uuid(), ?, ?, b.start_min, b.end_min, b.category, b.activity, 'ROUTINE' "
                + "from routine r join routine_block b on b.routine_id = r.id ";
        if (override.isPresent()) db.update(insert + "where r.id = ?", ws, day, override.get());
        else db.update(insert + "where r.workspace_id = ? and r.active and (r.weekdays & ?) <> 0", ws, day, ws, bit(day));
    }

    static int bit(LocalDate day) {
        return 1 << (day.getDayOfWeek().getValue() - 1);
    }
}
