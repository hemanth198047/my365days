package com.my365days.goal;

import com.my365days.core.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.LocalDate;
import java.util.*;
import org.springframework.web.bind.annotation.*;

/** Milestones and "depends on" links between goals. */
@RestController
@RequestMapping("/api/goals/{goalId}")
public class GoalExtrasController {
    public record Milestone(@NotBlank @Size(max = 200) String title, LocalDate dueDate, boolean done, @Size(max = 2000) String evidence) {}

    private final Db db;
    private final Current current;

    GoalExtrasController(Db db, Current current) {
        this.db = db;
        this.current = current;
    }

    @GetMapping("/extras")
    public Map<String, Object> extras(@PathVariable UUID goalId) {
        own(goalId);
        return Map.of(
                "milestones", db.rows("select id, title, due_date, done, evidence from milestone where goal_id = ? order by due_date nulls last, title", goalId),
                "dependsOn", db.rows("select g.id, g.title, g.status from goal_dependency d join goal g on g.id = d.depends_on_id where d.goal_id = ?", goalId));
    }

    @PostMapping("/milestones")
    public void add(@PathVariable UUID goalId, @Valid @RequestBody Milestone m) {
        own(goalId);
        db.update("insert into milestone(id, goal_id, title, due_date, done, evidence) values (?,?,?,?,?,?)",
                UUID.randomUUID(), goalId, m.title(), m.dueDate(), m.done(), m.evidence());
    }

    @PutMapping("/milestones/{id}")
    public void update(@PathVariable UUID goalId, @PathVariable UUID id, @Valid @RequestBody Milestone m) {
        own(goalId);
        db.require(db.update("update milestone set title=?, due_date=?, done=?, evidence=? where id=? and goal_id=?",
                m.title(), m.dueDate(), m.done(), m.evidence(), id, goalId));
    }

    @DeleteMapping("/milestones/{id}")
    public void delete(@PathVariable UUID goalId, @PathVariable UUID id) {
        own(goalId);
        db.require(db.update("delete from milestone where id = ? and goal_id = ?", id, goalId));
    }

    @PostMapping("/depends-on/{other}")
    public void depend(@PathVariable UUID goalId, @PathVariable UUID other) {
        own(goalId);
        own(other);
        boolean cycle = goalId.equals(other) || db.find("""
                with recursive chain(id) as (
                  select depends_on_id from goal_dependency where goal_id = ?
                  union select d.depends_on_id from goal_dependency d join chain c on d.goal_id = c.id)
                select 1 from chain where id = ?""", other, goalId).isPresent();
        if (cycle) throw ApiException.bad("That would make the goals depend on each other in a circle");
        db.update("insert into goal_dependency(goal_id, depends_on_id) values (?,?) on conflict do nothing", goalId, other);
    }

    @DeleteMapping("/depends-on/{other}")
    public void remove(@PathVariable UUID goalId, @PathVariable UUID other) {
        own(goalId);
        db.update("delete from goal_dependency where goal_id = ? and depends_on_id = ?", goalId, other);
    }

    private void own(UUID goal) {
        db.one("select 1 from goal where id = ? and workspace_id = ?", goal, current.workspace());
    }
}
