package com.my365days.goal;

import com.my365days.core.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.LocalDate;
import java.util.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

/** Lays out a year: one goal for each thing named, split into quarters. Running it again adds only what is missing. */
@RestController
public class PrepareYearController {
    private final Db db;
    private final Current current;

    PrepareYearController(Db db, Current current) {
        this.db = db;
        this.current = current;
    }

    public record Intention(@NotBlank @Size(max = 150) String title, @Size(max = 60) String category) {}

    public record Plan(@NotEmpty @Size(max = 10) List<@Valid Intention> goals) {}

    @PostMapping("/api/years/{year}/prepare")
    @Transactional
    public Map<String, Integer> prepare(@PathVariable int year, @Valid @RequestBody Plan plan) {
        if (year < 1970 || year > 2200) throw ApiException.bad("Year is out of range");
        UUID ws = current.workspace();
        int added = 0;
        for (var g : plan.goals()) {
            LocalDate start = LocalDate.of(year, 1, 1);
            var existing = db.find("select id from goal where workspace_id = ? and level = 'YEAR' and title = ? and start_date = ?", ws, g.title().trim(), start);
            UUID parent = existing.map(r -> (UUID) r.get("id")).orElseGet(UUID::randomUUID);
            if (existing.isEmpty()) added += insert(ws, parent, null, g.title().trim(), "YEAR", g.category(), start, LocalDate.of(year, 12, 31));
            for (int q = 0; q < 4; q++) {
                LocalDate from = start.plusMonths(3L * q);
                String title = "Q" + (q + 1) + ": " + g.title().trim();
                if (db.find("select 1 as x from goal where workspace_id = ? and title = ? and start_date = ?", ws, title, from).isEmpty())
                    added += insert(ws, UUID.randomUUID(), parent, title, "QUARTER", g.category(), from, from.plusMonths(3).minusDays(1));
            }
        }
        return Map.of("added", added);
    }

    private int insert(UUID ws, UUID id, UUID parent, String title, String level, String category, LocalDate from, LocalDate to) {
        return db.update("insert into goal(id, workspace_id, parent_id, title, level, category, start_date, due_date) values (?,?,?,?,?,?,?,?)",
                id, ws, parent, title, level, category, from, to);
    }
}
