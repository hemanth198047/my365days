package com.my365days.goal;

import com.my365days.core.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.LocalDate;
import java.util.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/goals")
public class GoalController {
    /** Ordered from widest to narrowest; a child must be narrower than or equal to its parent. */
    public enum Level { LIFETIME, YEARS_25, YEARS_10, YEARS_5, YEARS_3, YEAR, HALF_YEAR, QUARTER, MONTH, WEEK }
    public enum Status { NOT_STARTED, IN_PROGRESS, ACHIEVED, POSTPONED, CANCELLED }

    public record Goal(UUID parentId, @NotBlank @Size(max = 200) String title, @Size(max = 4000) String description,
                       @NotNull Level level, @Size(max = 80) String category, Status status,
                       @Min(1) @Max(5) Integer priority, LocalDate startDate, LocalDate dueDate,
                       @Min(0) @Max(100) Integer progress, @Size(max = 2000) String successCriteria,
                       @Size(max = 2000) String constraintNote, @Size(max = 2000) String actualOutcome,
                       @Size(max = 80) String reviewRhythm) {}

    private final Db db;
    private final Current current;

    private final com.my365days.billing.Entitlements entitlements;

    GoalController(Db db, Current current, com.my365days.billing.Entitlements entitlements) {
        this.entitlements = entitlements;
        this.db = db;
        this.current = current;
    }

    @GetMapping
    public List<Map<String, Object>> list() {
        return db.rows("""
                select g.*, (select count(*) from task t where t.goal_id = g.id) as task_count,
                       (select count(*) from task t where t.goal_id = g.id and t.status = 'DONE') as task_done
                from goal g where g.workspace_id = ? order by g.start_date nulls last, g.priority, g.title""", current.workspace());
    }

    @PostMapping
    public Map<String, Object> create(@Valid @RequestBody Goal g) {
        UUID id = UUID.randomUUID();
        entitlements.requireGoalRoom(current.workspace());
        check(id, g);
        db.update("""
                insert into goal(parent_id, title, description, level, category, status, priority, start_date, due_date,
                  progress, success_criteria, constraint_note, actual_outcome, review_rhythm, id, workspace_id)
                values (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)""", values(id, g));
        return Map.of("id", id);
    }

    @PutMapping("/{id}")
    public void update(@PathVariable UUID id, @Valid @RequestBody Goal g) {
        check(id, g);
        db.require(db.update("""
                update goal set parent_id=?, title=?, description=?, level=?, category=?, status=?, priority=?, start_date=?,
                  due_date=?, progress=?, success_criteria=?, constraint_note=?, actual_outcome=?, review_rhythm=?, updated_at=now()
                where id=? and workspace_id=?""", values(id, g)));
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable UUID id) {
        db.require(db.update("delete from goal where id = ? and workspace_id = ?", id, current.workspace()));
    }

    private Object[] values(UUID id, Goal g) {
        return new Object[]{g.parentId(), g.title().trim(), g.description(), g.level(), g.category(),
                g.status() == null ? Status.NOT_STARTED : g.status(), g.priority() == null ? 3 : g.priority(),
                g.startDate(), g.dueDate(), g.progress() == null ? 0 : g.progress(), g.successCriteria(),
                g.constraintNote(), g.actualOutcome(), g.reviewRhythm(), id, current.workspace()};
    }

    private void check(UUID id, Goal g) {
        if (g.startDate() != null && g.dueDate() != null && g.dueDate().isBefore(g.startDate()))
            throw ApiException.bad("The due date is before the start date");
        UUID parent = g.parentId();
        if (parent == null) return;
        var p = db.one("select level from goal where id = ? and workspace_id = ?", parent, current.workspace());
        if (Level.valueOf((String) p.get("level")).ordinal() > g.level().ordinal())
            throw ApiException.bad("A goal cannot be broader than its parent");
        // Walk upwards to reject cycles.
        for (int depth = 0; parent != null; depth++) {
            if (parent.equals(id) || depth > 50) throw ApiException.bad("A goal cannot be its own ancestor");
            parent = (UUID) db.one("select parent_id from goal where id = ?", parent).get("parentId");
        }
    }
}
