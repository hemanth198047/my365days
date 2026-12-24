package com.my365days.routine;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.my365days.core.Db;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.UUID;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

/** Gives every new workspace the starter routines from the family planner template. */
@Component
public class RoutineSeeder {
    public record Block(int startMin, int endMin, String category, String activity) {}
    public record Seed(String name, String variant, int weekdays, List<Block> blocks) {}

    private final Db db;
    private final List<Seed> seeds;

    RoutineSeeder(Db db, ObjectMapper json) {
        this.db = db;
        try (var in = new ClassPathResource("seed/routines.json").getInputStream()) {
            seeds = json.readValue(in, new TypeReference<>() {});
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public void seed(UUID workspace) {
        // Default 60 minute focus routine from the planner template.
        int[] ends = {3, 5, 25, 30, 50, 55, 58, 60};
        String[] steps = {"Settle, clear distractions", "Write one outcome and next action", "Work on the highest-priority task",
                "Move, rest eyes, drink water", "Continue focused work", "Test or check the result", "Write result and next step", "Close tools and transition"};
        for (int i = 0, from = 0; i < ends.length; from = ends[i++])
            db.update("insert into focus_step(workspace_id, start_second, end_second, routine) values (?,?,?,?)", workspace, from * 60, ends[i] * 60, steps[i]);
        for (Seed s : seeds) {
            UUID id = UUID.randomUUID();
            db.update("insert into routine(id, workspace_id, name, variant, weekdays) values (?,?,?,?,?)",
                    id, workspace, s.name(), s.variant(), s.weekdays());
            for (Block b : s.blocks())
                db.update("insert into routine_block(id, routine_id, start_min, end_min, category, activity) values (?,?,?,?,?,?)",
                        UUID.randomUUID(), id, b.startMin(), b.endMin(), b.category(), b.activity());
        }
    }
}
