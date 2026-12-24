package com.my365days.daily;

import com.my365days.core.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.LocalDate;
import java.util.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

/** The daily priorities and actuals row. A missing value means unreported, never zero. */
@RestController
@RequestMapping("/api/daily/{day}")
public class DailyController {
    public enum DayStatus { COMPLETE, PARTIAL, SKIPPED, REST }

    public record Track(@NotBlank @Size(max = 80) String area, @Size(max = 2000) String priorityText,
                        @DecimalMin("0") @DecimalMax("24") Double plannedHours,
                        @DecimalMin("0") @DecimalMax("24") Double actualHours) {}

    public record Daily(@Size(max = 500) String weeklyFocus, @Size(max = 2000) String primaryPriority,
                        @Size(max = 2000) String sideAction, @Size(max = 2000) String familyFocus, DayStatus status,
                        @DecimalMin("0") @DecimalMax("24") Double sleepHours, @Min(0) @Max(1440) Integer movementMin,
                        @Min(0) Integer customerTalks, @Size(max = 4000) String notes, @Size(max = 4000) String reflection,
                        List<@Valid Track> tracks) {}

    private final Db db;
    private final Current current;

    DailyController(Db db, Current current) {
        this.db = db;
        this.current = current;
    }

    @GetMapping
    public Map<String, Object> get(@PathVariable LocalDate day) {
        UUID ws = current.workspace();
        Map<String, Object> out = new LinkedHashMap<>(db.find("select * from daily_plan where workspace_id = ? and day = ?", ws, day).orElse(Map.of()));
        out.remove("workspaceId");
        out.put("day", day);
        out.put("tracks", db.rows("select area, priority_text, planned_hours, actual_hours from daily_track where workspace_id = ? and day = ? order by area", ws, day));
        out.put("money", db.rows("select stream, type, sum(amount) as amount from financial_entry where workspace_id = ? and day = ? group by stream, type order by stream, type", ws, day));
        return out;
    }

    @PutMapping
    @Transactional
    public void put(@PathVariable LocalDate day, @Valid @RequestBody Daily d) {
        UUID ws = current.workspace();
        db.update("""
                insert into daily_plan(workspace_id, day, weekly_focus, primary_priority, side_action, family_focus, status,
                  sleep_hours, movement_min, customer_talks, notes, reflection) values (?,?,?,?,?,?,?,?,?,?,?,?)
                on conflict (workspace_id, day) do update set weekly_focus=excluded.weekly_focus,
                  primary_priority=excluded.primary_priority, side_action=excluded.side_action, family_focus=excluded.family_focus,
                  status=excluded.status, sleep_hours=excluded.sleep_hours, movement_min=excluded.movement_min,
                  customer_talks=excluded.customer_talks, notes=excluded.notes, reflection=excluded.reflection""",
                ws, day, d.weeklyFocus(), d.primaryPriority(), d.sideAction(), d.familyFocus(), d.status(), d.sleepHours(),
                d.movementMin(), d.customerTalks(), d.notes(), d.reflection());
        if (d.tracks() == null) return;
        db.update("delete from daily_track where workspace_id = ? and day = ?", ws, day);
        for (Track t : d.tracks())
            db.update("insert into daily_track(workspace_id, day, area, priority_text, planned_hours, actual_hours) values (?,?,?,?,?,?)",
                    ws, day, t.area().trim(), t.priorityText(), t.plannedHours(), t.actualHours());
    }
}
