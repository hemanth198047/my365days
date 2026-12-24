package com.my365days.routine;

import com.my365days.core.*;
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

    void own(UUID id) {
        db.one("select 1 from routine where id = ? and workspace_id = ?", id, current.workspace());
    }
}
