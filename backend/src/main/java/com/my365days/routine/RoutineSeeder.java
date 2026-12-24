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
