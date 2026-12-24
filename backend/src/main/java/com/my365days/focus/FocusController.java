package com.my365days.focus;

import com.my365days.core.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.*;
import org.springframework.web.bind.annotation.*;

/** Timers are stored as instants, so they stay correct when a tab sleeps or a device locks. */
@RestController
@RequestMapping("/api/focus")
public class FocusController {
    public record Start(@NotBlank @Size(max = 500) String objective, @Min(1) @Max(240) int minutes, UUID taskId) {}
    public record Finish(boolean completed, @Size(max = 4000) String notes) {}

    private static final String ELAPSED =
            "greatest(0, extract(epoch from (coalesce(ended_at, paused_at, now()) - started_at))::int - paused_seconds)";

    private final Db db;
    private final Current current;

    FocusController(Db db, Current current) {
        this.db = db;
        this.current = current;
    }

    @GetMapping("/active")
    public Map<String, Object> active() {
        Map<String, Object> out = new HashMap<>();
        out.put("session", db.find("select *, " + ELAPSED + " as elapsed_seconds from focus_session where workspace_id = ? and ended_at is null",
                current.workspace()).orElse(null));
        out.put("serverNow", Instant.now());
        return out;
    }

    @PostMapping
    public void start(@Valid @RequestBody Start s) {
        UUID ws = current.workspace();
        if (s.taskId() != null) db.one("select 1 from task where id = ? and workspace_id = ?", s.taskId(), ws);
        if (db.find("select 1 from focus_session where workspace_id = ? and ended_at is null", ws).isPresent())
            throw ApiException.conflict("A focus session is already running");
        db.update("insert into focus_session(id, workspace_id, task_id, objective, planned_seconds, started_at) values (?,?,?,?,?,?)",
                UUID.randomUUID(), ws, s.taskId(), s.objective(), s.minutes() * 60, Instant.now());
    }

    @PostMapping("/pause")
    public void pause() {
        change("paused_at = now()", "paused_at is null");
    }

    @PostMapping("/resume")
    public void resume() {
        change("paused_seconds = paused_seconds + extract(epoch from (now() - paused_at))::int, paused_at = null", "paused_at is not null");
    }

    @PostMapping("/distraction")
    public void distraction() {
        change("distractions = distractions + 1", "true");
    }

    @PostMapping("/finish")
    public void finish(@Valid @RequestBody Finish f) {
        db.require(db.update("update focus_session set ended_at = coalesce(paused_at, now()), completed = ?, notes = ? where workspace_id = ? and ended_at is null",
                f.completed(), f.notes(), current.workspace()));
    }

    @GetMapping("/history")
    public Map<String, Object> history() {
        UUID ws = current.workspace();
        return Map.of(
                "sessions", db.rows("select *, " + ELAPSED + " as elapsed_seconds from focus_session where workspace_id = ? and ended_at is not null order by started_at desc limit 100", ws),
                "stats", db.one("select count(*)::int as sessions, count(*) filter (where completed)::int as completed, coalesce(sum(" + ELAPSED
                        + "),0)::bigint as seconds, coalesce(sum(distractions),0)::int as distractions from focus_session where workspace_id = ? and ended_at is not null", ws));
    }

    @GetMapping("/steps")
    public List<Map<String, Object>> steps() {
        return db.rows("select start_second, end_second, routine, own_action from focus_step where workspace_id = ? order by start_second", current.workspace());
    }

    private void change(String set, String when) {
        db.require(db.update("update focus_session set " + set + " where workspace_id = ? and ended_at is null and " + when, current.workspace()));
    }
}
