package com.my365days.goal;

import com.my365days.core.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

/** Key results, risks, evidence, history and the pace forecast of a goal. */
@RestController
@RequestMapping("/api/goals/{goalId}")
public class GoalTrackingController {
    public record KeyResult(@NotBlank @Size(max = 200) String title, @Size(max = 40) String unit,
                            @NotNull @Digits(integer = 12, fraction = 2) BigDecimal startValue,
                            @NotNull @Digits(integer = 12, fraction = 2) BigDecimal targetValue,
                            @NotNull @Digits(integer = 12, fraction = 2) BigDecimal currentValue) {}
    public record Risk(@NotBlank @Size(max = 200) String title, @Min(1) @Max(3) int likelihood, @Min(1) @Max(3) int impact,
                       @Size(max = 2000) String response, boolean closed) {}
    public record Evidence(@NotBlank @Size(max = 2000) String note, @Size(max = 1000) @Pattern(regexp = "^$|https?://\\S+", message = "must be a web address") String link) {}

    private final Db db;
    private final Current current;

    GoalTrackingController(Db db, Current current) {
        this.db = db;
        this.current = current;
    }

    @GetMapping("/tracking")
    public Map<String, Object> tracking(@PathVariable UUID goalId) {
        var goal = own(goalId);
        var risks = db.rows("select id, title, likelihood, impact, response, closed from goal_risk where goal_id = ? order by closed, likelihood * impact desc, title", goalId);
        var waiting = db.rows("select g.title from goal_dependency d join goal g on g.id = d.depends_on_id where d.goal_id = ? and g.status <> 'ACHIEVED'", goalId)
                .stream().map(r -> (String) r.get("title")).toList();
        int high = (int) risks.stream().filter(r -> !(Boolean) r.get("closed") && (Integer) r.get("likelihood") * (Integer) r.get("impact") >= 6).count();
        LocalDate today = LocalDate.now(ZoneId.of((String) db.one("select timezone from app_user where id = ?", current.user()).get("timezone")));
        return Map.of(
                "keyResults", db.rows("select id, title, unit, start_value, target_value, current_value from key_result where goal_id = ? order by title", goalId),
                "risks", risks,
                "evidence", db.rows("select id, at, note, link from goal_evidence where goal_id = ? order by at desc", goalId),
                "history", db.rows("select at, changes::text as changes from goal_history where goal_id = ? order by at desc, id desc limit 100", goalId),
                "forecast", Forecast.of((String) goal.get("status"), (Integer) goal.get("progress"), (LocalDate) goal.get("startDate"),
                        (LocalDate) goal.get("dueDate"), today, waiting, high));
    }

    @PostMapping("/key-results")
    @Transactional
    public void addKeyResult(@PathVariable UUID goalId, @Valid @RequestBody KeyResult k) {
        own(goalId);
        check(k);
        db.update("insert into key_result(id, goal_id, title, unit, start_value, target_value, current_value) values (?,?,?,?,?,?,?)",
                UUID.randomUUID(), goalId, k.title().trim(), k.unit(), k.startValue(), k.targetValue(), k.currentValue());
        roll(goalId);
    }

    @PutMapping("/key-results/{id}")
    @Transactional
    public void changeKeyResult(@PathVariable UUID goalId, @PathVariable UUID id, @Valid @RequestBody KeyResult k) {
        own(goalId);
        check(k);
        db.require(db.update("update key_result set title=?, unit=?, start_value=?, target_value=?, current_value=? where id=? and goal_id=?",
                k.title().trim(), k.unit(), k.startValue(), k.targetValue(), k.currentValue(), id, goalId));
        roll(goalId);
    }

    @DeleteMapping("/key-results/{id}")
    @Transactional
    public void removeKeyResult(@PathVariable UUID goalId, @PathVariable UUID id) {
        own(goalId);
        db.require(db.update("delete from key_result where id = ? and goal_id = ?", id, goalId));
        roll(goalId);
    }

    @PostMapping("/risks")
    public void addRisk(@PathVariable UUID goalId, @Valid @RequestBody Risk r) {
        own(goalId);
        db.update("insert into goal_risk(id, goal_id, title, likelihood, impact, response, closed) values (?,?,?,?,?,?,?)",
                UUID.randomUUID(), goalId, r.title().trim(), r.likelihood(), r.impact(), r.response(), r.closed());
    }

    @PutMapping("/risks/{id}")
    public void changeRisk(@PathVariable UUID goalId, @PathVariable UUID id, @Valid @RequestBody Risk r) {
        own(goalId);
        db.require(db.update("update goal_risk set title=?, likelihood=?, impact=?, response=?, closed=? where id=? and goal_id=?",
                r.title().trim(), r.likelihood(), r.impact(), r.response(), r.closed(), id, goalId));
    }

    @DeleteMapping("/risks/{id}")
    public void removeRisk(@PathVariable UUID goalId, @PathVariable UUID id) {
        own(goalId);
        db.require(db.update("delete from goal_risk where id = ? and goal_id = ?", id, goalId));
    }

    @PostMapping("/evidence")
    public void addEvidence(@PathVariable UUID goalId, @Valid @RequestBody Evidence e) {
        own(goalId);
        db.update("insert into goal_evidence(id, goal_id, note, link) values (?,?,?,?)", UUID.randomUUID(), goalId, e.note().trim(),
                e.link() == null || e.link().isBlank() ? null : e.link());
    }

    @DeleteMapping("/evidence/{id}")
    public void removeEvidence(@PathVariable UUID goalId, @PathVariable UUID id) {
        own(goalId);
        db.require(db.update("delete from goal_evidence where id = ? and goal_id = ?", id, goalId));
    }

    private static void check(KeyResult k) {
        if (k.startValue().compareTo(k.targetValue()) == 0) throw ApiException.bad("The target must differ from the starting value");
    }

    /** A goal with key results takes its progress from their average. A goal without any keeps what was entered. */
    private void roll(UUID goalId) {
        db.update("""
                update goal set progress = a.p, updated_at = now()
                from (select round(avg(greatest(0, least(100, 100 * (current_value - start_value) / (target_value - start_value)))))::int as p
                      from key_result where goal_id = ?) a
                where id = ? and a.p is not null""", goalId, goalId);
    }

    private Map<String, Object> own(UUID goal) {
        return db.one("select status, progress, start_date, due_date from goal where id = ? and workspace_id = ?", goal, current.workspace());
    }
}
