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
                       @Size(max = 2000) String evidence) {}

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
                select t.*, g.title as goal_title from task t left join goal g on g.id = t.goal_id
                where t.workspace_id = ? and (not ? or t.status in ('TODO','IN_PROGRESS'))
                order by (t.status in ('DONE','SKIPPED')), t.due_date nulls last, t.priority, t.created_at
                limit 200 offset ?""", current.workspace(), openOnly, Math.max(page, 0) * 200);
    }

    @PostMapping
    public Map<String, Object> create(@Valid @RequestBody Task t) {
        UUID id = UUID.randomUUID();
        db.update("""
                insert into task(goal_id, title, notes, category, status, priority, due_date, estimate_min, delegated_to,
                  evidence, id, workspace_id) values (?,?,?,?,?,?,?,?,?,?,?,?)""", values(id, t));
        return Map.of("id", id);
    }

    @PutMapping("/{id}")
    public void update(@PathVariable UUID id, @Valid @RequestBody Task t) {
        db.require(db.update("""
                update task set goal_id=?, title=?, notes=?, category=?, status=?, priority=?, due_date=?, estimate_min=?,
                  delegated_to=?, evidence=?, updated_at=now() where id=? and workspace_id=?""", values(id, t)));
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
                t.estimateMin(), t.delegatedTo(), t.evidence(), id, ws};
    }
}
