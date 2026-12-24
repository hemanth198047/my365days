package com.my365days.goal;

import com.my365days.core.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

/** A goal's plan as a reusable file: steps, key results and tasks, with dates kept only as days from the start. */
@RestController
@RequestMapping("/api/goals")
public class GoalCopyController {
    public record Step(@NotBlank @Size(max = 200) String title, @Min(0) @Max(3660) Integer dueAfterDays) {}
    public record Result(@NotBlank @Size(max = 200) String title, @Size(max = 40) String unit, @NotNull BigDecimal startValue, @NotNull BigDecimal targetValue) {}
    public record Work(@NotBlank @Size(max = 300) String title, @Min(5) @Max(480) Integer estimateMin, @Min(0) @Max(3660) Integer dueAfterDays) {}
    public record File(@NotBlank @Size(max = 200) String title, @Pattern(regexp = "LIFE|FIVE_YEAR|YEAR|HALF_YEAR|QUARTER|MONTH|WEEK") @NotNull String level,
                       @Size(max = 60) String category, @Size(max = 4000) String description, @Size(max = 2000) String successCriteria,
                       @Min(0) @Max(3660) Integer lengthDays, @NotNull @Size(max = 100) List<@Valid Step> milestones,
                       @NotNull @Size(max = 30) List<@Valid Result> keyResults, @NotNull @Size(max = 200) List<@Valid Work> tasks) {}

    private final Db db;
    private final Current current;

    GoalCopyController(Db db, Current current) {
        this.db = db;
        this.current = current;
    }

    @GetMapping("/{id}/template")
    public File export(@PathVariable UUID id) {
        var g = db.one("select title, level, category, description, success_criteria, start_date, due_date from goal where id = ? and workspace_id = ?",
                id, current.workspace());
        LocalDate start = (LocalDate) g.get("startDate");
        return new File((String) g.get("title"), (String) g.get("level"), (String) g.get("category"), (String) g.get("description"),
                (String) g.get("successCriteria"), after(start, (LocalDate) g.get("dueDate")),
                db.rows("select title, due_date from milestone where goal_id = ? order by due_date nulls last", id).stream()
                        .map(r -> new Step((String) r.get("title"), after(start, (LocalDate) r.get("dueDate")))).toList(),
                db.rows("select title, unit, start_value, target_value from key_result where goal_id = ?", id).stream()
                        .map(r -> new Result((String) r.get("title"), (String) r.get("unit"), (BigDecimal) r.get("startValue"), (BigDecimal) r.get("targetValue"))).toList(),
                db.rows("select title, estimate_min, due_date from task where goal_id = ? and workspace_id = ? order by due_date nulls last limit 200", id, current.workspace()).stream()
                        .map(r -> new Work((String) r.get("title"), (Integer) r.get("estimateMin"), after(start, (LocalDate) r.get("dueDate")))).toList());
    }

    /** Creates a new goal from the file, dated from the day given. Progress starts again from nothing. */
    @PostMapping("/from-template")
    @Transactional
    public Map<String, UUID> create(@RequestParam LocalDate start, @Valid @RequestBody File f) {
        if (start.getYear() < 1970 || start.getYear() > 2200) throw ApiException.bad("Date is out of range");
        UUID ws = current.workspace(), id = UUID.randomUUID();
        db.update("insert into goal(id, workspace_id, title, level, category, description, success_criteria, start_date, due_date) values (?,?,?,?,?,?,?,?,?)",
                id, ws, f.title(), f.level(), f.category(), f.description(), f.successCriteria(), start, on(start, f.lengthDays()));
        for (var m : f.milestones())
            db.update("insert into milestone(id, goal_id, title, due_date) values (?,?,?,?)", UUID.randomUUID(), id, m.title(), on(start, m.dueAfterDays()));
        for (var r : f.keyResults()) {
            if (r.startValue().compareTo(r.targetValue()) == 0 || r.startValue().abs().compareTo(BigDecimal.valueOf(1e11)) > 0 || r.targetValue().abs().compareTo(BigDecimal.valueOf(1e11)) > 0)
                throw ApiException.bad("A key result has an impossible target");
            db.update("insert into key_result(id, goal_id, title, unit, start_value, target_value, current_value) values (?,?,?,?,?,?,?)",
                    UUID.randomUUID(), id, r.title(), r.unit(), r.startValue(), r.targetValue(), r.startValue());
        }
        for (var t : f.tasks())
            db.update("insert into task(id, workspace_id, goal_id, title, estimate_min, due_date) values (?,?,?,?,?,?)",
                    UUID.randomUUID(), ws, id, t.title(), t.estimateMin(), on(start, t.dueAfterDays()));
        return Map.of("id", id);
    }

    private static Integer after(LocalDate start, LocalDate date) {
        return start == null || date == null || date.isBefore(start) ? null : (int) Math.min(3660, ChronoUnit.DAYS.between(start, date));
    }

    private static LocalDate on(LocalDate start, Integer days) {
        return days == null ? null : start.plusDays(days);
    }
}
