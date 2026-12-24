package com.my365days.planner;

import com.my365days.core.*;
import java.time.*;
import java.util.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

/** Start, pause, resume and finish for a block on the timeline, so actual time comes from the clock. */
@RestController
@RequestMapping("/api/days/{day}/timer/{startMin}")
public class TimerController {
    private final Db db;
    private final Current current;
    private final DayService days;

    TimerController(Db db, Current current, DayService days) {
        this.db = db;
        this.current = current;
        this.days = days;
    }

    @GetMapping
    public Map<String, Object> get(@PathVariable LocalDate day, @PathVariable int startMin) {
        var row = db.find("select running_since, seconds from block_timer where workspace_id = ? and day = ? and start_min = ?",
                current.workspace(), day, startMin);
        int seconds = row.map(r -> (Integer) r.get("seconds")).orElse(0);
        Instant since = row.map(r -> (Instant) r.get("runningSince")).orElse(null);
        if (since != null) seconds += (int) Duration.between(since, Instant.now()).getSeconds();
        return Map.of("running", since != null, "seconds", seconds, "started", row.isPresent());
    }

    /** Starting an already running timer changes nothing. */
    @PostMapping("/start")
    @Transactional
    public Map<String, Object> start(@PathVariable LocalDate day, @PathVariable int startMin) {
        UUID ws = current.workspace();
        mark(ws, day, startMin, "IN_PROGRESS", null);
        db.update("""
                insert into block_timer(workspace_id, day, start_min, running_since) values (?,?,?,now())
                on conflict (workspace_id, day, start_min) do update set running_since = coalesce(block_timer.running_since, now())""", ws, day, startMin);
        return get(day, startMin);
    }

    @PostMapping("/pause")
    @Transactional
    public Map<String, Object> pause(@PathVariable LocalDate day, @PathVariable int startMin) {
        db.update("""
                update block_timer set seconds = seconds + greatest(0, extract(epoch from now() - running_since))::int, running_since = null
                where workspace_id = ? and day = ? and start_min = ? and running_since is not null""", current.workspace(), day, startMin);
        return get(day, startMin);
    }

    /** Records the block as done with the timed minutes, at most one day. */
    @PostMapping("/finish")
    @Transactional
    public Map<String, Object> finish(@PathVariable LocalDate day, @PathVariable int startMin) {
        pause(day, startMin);
        var timed = get(day, startMin);
        if (!(Boolean) timed.get("started")) throw ApiException.bad("Start the timer first");
        mark(current.workspace(), day, startMin, "COMPLETE", Math.min(1440, ((Integer) timed.get("seconds") + 30) / 60));
        return timed;
    }

    private void mark(UUID ws, LocalDate day, int startMin, String status, Integer actual) {
        days.materialize(ws, day);
        db.require(db.update("update time_block set status = ?, actual_min = coalesce(?, actual_min) where workspace_id = ? and day = ? and start_min = ?",
                status, actual, ws, day, startMin));
    }
}
