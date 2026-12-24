package com.my365days.task;

import com.my365days.core.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.LocalDate;
import java.util.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/tasks")
public class TaskController {
    public enum Status { TODO, IN_PROGRESS, DONE, SKIPPED, DELEGATED }

    public record Task(UUID goalId, @NotBlank @Size(max = 200) String title, @Size(max = 4000) String notes,
                       @Size(max = 80) String category, Status status, @Min(1) @Max(5) Integer priority,
                       LocalDate dueDate, @Min(5) @Max(1440) Integer estimateMin, @Size(max = 80) String delegatedTo,
                       @Size(max = 2000) String evidence, @Pattern(regexp = "^$|MORNING|AFTERNOON|EVENING") String preferredTime) {}

    private final Db db;
    private final Current current;

    TaskController(Db db, Current current) {
        this.db = db;
        this.current = current;
    }

    @GetMapping
    public List<Map<String, Object>> list(@RequestParam(defaultValue = "false") boolean openOnly,
                                          @RequestParam(defaultValue = "0") int page) {
        return db.rows("""
                select t.*, g.title as goal_title,
                  (select string_agg(d.depends_on_id::text, ',') from task_dependency d where d.task_id = t.id) as depends_on
                from task t left join goal g on g.id = t.goal_id
                where t.workspace_id = ? and (not ? or t.status in ('TODO','IN_PROGRESS'))
                order by (t.status in ('DONE','SKIPPED')), t.due_date nulls last, t.priority, t.created_at
                limit 200 offset ?""", current.workspace(), openOnly, Math.max(page, 0) * 200);
    }

    @PostMapping
    public Map<String, Object> create(@Valid @RequestBody Task t) {
        UUID id = UUID.randomUUID();
        db.update("""
                insert into task(goal_id, title, notes, category, status, priority, due_date, estimate_min, delegated_to,
                  evidence, preferred_time, id, workspace_id) values (?,?,?,?,?,?,?,?,?,?,?,?,?)""", values(id, t));
        return Map.of("id", id);
    }

    @PutMapping("/{id}")
    public void update(@PathVariable UUID id, @Valid @RequestBody Task t,
                       @RequestParam(required = false) java.time.Instant seen) {
        // A change made from an older copy, such as one queued offline, is refused rather than overwriting newer work.
        if (seen != null && db.find("select 1 from task where id = ? and workspace_id = ? and updated_at > ?", id, current.workspace(), seen.plusMillis(1)).isPresent())
            throw new ApiException(org.springframework.http.HttpStatus.CONFLICT, "This task was changed elsewhere since you opened it");
        db.require(db.update("""
                update task set goal_id=?, title=?, notes=?, category=?, status=?, priority=?, due_date=?, estimate_min=?,
                  delegated_to=?, evidence=?, preferred_time=?, updated_at=now() where id=? and workspace_id=?""", values(id, t)));
    }

    /** The chain of goals a task serves, nearest first. */
    @GetMapping("/{id}/why")
    public Map<String, Object> why(@PathVariable UUID id) {
        var task = db.one("select title, goal_id from task where id = ? and workspace_id = ?", id, current.workspace());
        return Map.of("task", task.get("title"), "goals", db.rows("""
                with recursive up(id, parent_id, title, level, success_criteria, depth) as (
                  select id, parent_id, title, level, success_criteria, 0 from goal where id = ?
                  union all select g.id, g.parent_id, g.title, g.level, g.success_criteria, up.depth + 1
                    from goal g join up on g.id = up.parent_id where up.depth < 20)
                select title, level, success_criteria from up order by depth""", task.get("goalId")));
    }

    @PostMapping("/{id}/depends-on/{other}")
    public void depend(@PathVariable UUID id, @PathVariable UUID other) {
        own(id);
        own(other);
        boolean cycle = id.equals(other) || db.find("""
                with recursive chain(id) as (
                  select depends_on_id from task_dependency where task_id = ?
                  union select d.depends_on_id from task_dependency d join chain c on d.task_id = c.id)
                select 1 from chain where id = ?""", other, id).isPresent();
        if (cycle) throw ApiException.bad("That would make the tasks wait for each other");
        db.update("insert into task_dependency(task_id, depends_on_id) values (?,?) on conflict do nothing", id, other);
    }

    @DeleteMapping("/{id}/depends-on/{other}")
    public void release(@PathVariable UUID id, @PathVariable UUID other) {
        own(id);
        db.update("delete from task_dependency where task_id = ? and depends_on_id = ?", id, other);
    }

    private void own(UUID task) {
        db.one("select 1 from task where id = ? and workspace_id = ?", task, current.workspace());
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable UUID id) {
        db.require(db.update("delete from task where id = ? and workspace_id = ?", id, current.workspace()));
    }

    private Object[] values(UUID id, Task t) {
        UUID ws = current.workspace();
        if (t.goalId() != null) db.one("select 1 from goal where id = ? and workspace_id = ?", t.goalId(), ws);
        return new Object[]{t.goalId(), t.title().trim(), t.notes(), t.category(),
                t.status() == null ? Status.TODO : t.status(), t.priority() == null ? 3 : t.priority(), t.dueDate(),
                t.estimateMin(), t.delegatedTo(), t.evidence(),
                t.preferredTime() == null || t.preferredTime().isEmpty() ? null : t.preferredTime(), id, ws};
    }
}
