package com.my365days.routine;

import com.my365days.core.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.LocalDate;
import java.util.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/routines")
public class RoutineController {
    private final Db db;
    private final Current current;

    RoutineController(Db db, Current current) {
        this.db = db;
        this.current = current;
    }

    @GetMapping
    public List<Map<String, Object>> list() {
        return db.rows("select id, name, variant, weekdays, active from routine where workspace_id = ? order by name, variant", current.workspace());
    }

    @GetMapping("/{id}/blocks")
    public List<Map<String, Object>> blocks(@PathVariable UUID id) {
        own(id);
        return db.rows("select id, start_min, end_min, category, activity from routine_block where routine_id = ? order by start_min", id);
    }

    /** Activates one profile (all its variants) and deactivates the others. Stored days are not touched. */
    @PostMapping("/activate")
    @Transactional
    public void activate(@RequestParam String name) {
        UUID ws = current.workspace();
        db.one("select 1 from routine where workspace_id = ? and name = ? limit 1", ws, name);
        db.update("update routine set active = (name = ?) where workspace_id = ?", name, ws);
    }

    public record NewRoutine(@NotBlank @Size(max = 80) String name, String copyFrom) {}
    public record Block(@Min(0) @Max(1439) int startMin, @Min(1) @Max(2880) int endMin,
                        @NotBlank @Size(max = 80) String category, @NotBlank @Size(max = 1000) String activity) {}
    public record DayOverride(UUID routineId) {}

    /** Creates a routine with weekday and weekend variants, optionally copied from another one. */
    @PostMapping
    @Transactional
    public void create(@Valid @RequestBody NewRoutine r) {
        UUID ws = current.workspace();
        String name = r.name().trim();
        if (db.find("select 1 from routine where workspace_id = ? and name = ?", ws, name).isPresent())
            throw ApiException.conflict("A routine with this name already exists");
        for (var variant : List.of(Map.entry("Weekday", 31), Map.entry("Weekend", 96))) {
            UUID id = UUID.randomUUID();
            db.update("insert into routine(id, workspace_id, name, variant, weekdays) values (?,?,?,?,?)", id, ws, name, variant.getKey(), variant.getValue());
            if (r.copyFrom() != null)
                db.update("""
                        insert into routine_block(id, routine_id, start_min, end_min, category, activity)
                        select gen_random_uuid(), ?, b.start_min, b.end_min, b.category, b.activity
                        from routine s join routine_block b on b.routine_id = s.id
                        where s.workspace_id = ? and s.name = ? and s.variant = ?""", id, ws, r.copyFrom(), variant.getKey());
        }
    }

    @PutMapping("/{id}/blocks")
    @Transactional
    public void replace(@PathVariable UUID id, @RequestBody List<@Valid Block> blocks) {
        own(id);
        if (blocks.size() > 200) throw ApiException.bad("Too many blocks");
        var sorted = blocks.stream().sorted(Comparator.comparingInt(Block::startMin)).toList();
        for (int i = 0; i < sorted.size(); i++) {
            Block b = sorted.get(i);
            if (b.startMin() < 0 || b.startMin() > 1439 || b.endMin() <= b.startMin() || b.endMin() > 2880
                    || b.category() == null || b.category().isBlank() || b.activity() == null || b.activity().isBlank())
                throw ApiException.bad("Every block needs a valid time, category and activity");
            if (i > 0 && sorted.get(i - 1).endMin() > b.startMin()) throw ApiException.bad("Blocks overlap at " + b.activity());
        }
        if (!sorted.isEmpty() && sorted.get(sorted.size() - 1).endMin() - 1440 > sorted.get(0).startMin())
            throw ApiException.bad("The last block runs into the first one");
        db.update("delete from routine_block where routine_id = ?", id);
        for (Block b : sorted)
            db.update("insert into routine_block(id, routine_id, start_min, end_min, category, activity) values (?,?,?,?,?,?)",
                    UUID.randomUUID(), id, b.startMin(), b.endMin(), b.category(), b.activity());
    }

    @DeleteMapping
    public void delete(@RequestParam String name) {
        if (db.update("delete from routine where workspace_id = ? and name = ? and not active", current.workspace(), name) == 0)
            throw ApiException.bad("The active routine cannot be deleted");
    }

    @PutMapping("/override/{day}")
    public void override(@PathVariable LocalDate day, @RequestBody DayOverride o) {
        UUID ws = current.workspace();
        if (o.routineId() == null) {
            db.update("delete from routine_override where workspace_id = ? and day = ?", ws, day);
            return;
        }
        own(o.routineId());
        if (db.find("select 1 from planned_day where workspace_id = ? and day = ?", ws, day).isPresent())
            throw ApiException.conflict("This day already has a saved schedule, so a routine cannot replace it");
        db.update("insert into routine_override(workspace_id, day, routine_id) values (?,?,?) on conflict (workspace_id, day) do update set routine_id = excluded.routine_id",
                ws, day, o.routineId());
    }

    void own(UUID id) {
        db.one("select 1 from routine where id = ? and workspace_id = ?", id, current.workspace());
    }
}
