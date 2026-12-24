package com.my365days.modules;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.my365days.core.*;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.*;
import org.springframework.core.io.ClassPathResource;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

/** Starting subjects and a timetable for a class. A starting point to edit, not any board's official timetable. */
@RestController
@RequestMapping("/api/study/classes")
public class StudyController {
    private static final String[] WEEK = {"Mon", "Tue", "Wed", "Thu", "Fri"};

    private final Db db;
    private final Current current;
    private final ObjectMapper json;
    private final JsonNode classes;

    StudyController(Db db, Current current, ObjectMapper json) {
        this.db = db;
        this.current = current;
        this.json = json;
        try (var in = new ClassPathResource("seed/classes.json").getInputStream()) {
            classes = json.readTree(in);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @GetMapping
    public List<Map<String, String>> list() {
        List<Map<String, String>> out = new ArrayList<>();
        classes.fields().forEachRemaining(e -> out.add(Map.of("id", e.getKey(), "label", e.getValue().path("label").asText())));
        return out;
    }

    @PostMapping("/{id}")
    @Transactional
    public Map<String, Integer> apply(@PathVariable String id) {
        JsonNode c = classes.path(id);
        if (c.isMissingNode()) throw ApiException.notFound("No such class template");
        UUID ws = current.workspace();
        if (db.find("select 1 from module_record where workspace_id = ? and type = 'class_slot' limit 1", ws).isPresent())
            throw ApiException.conflict("You already have a timetable");
        List<String> subjects = new ArrayList<>();
        int added = 0;
        for (JsonNode s : c.path("subjects")) {
            String name = s.asText();
            subjects.add(name);
            if (db.find("select 1 from module_record where workspace_id = ? and type = 'subject' and data->>'name' = ?", ws, name).isEmpty()) {
                insert(ws, "subject", Map.of("name", name));
                added++;
            }
        }
        int slot = 0;
        for (String day : WEEK)
            for (JsonNode time : c.path("day")) {
                String[] range = time.asText().split("-");
                insert(ws, "class_slot", Map.of("weekday", day, "start", range[0], "end", range[1], "name", subjects.get(slot++ % subjects.size())));
            }
        return Map.of("subjects", added, "classes", slot);
    }

    private void insert(UUID ws, String type, Map<String, ?> data) {
        try {
            db.update("insert into module_record(id, workspace_id, type, data) values (?,?,?,?::jsonb)", UUID.randomUUID(), ws, type, json.writeValueAsString(data));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
