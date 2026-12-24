package com.my365days.starters;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.my365days.billing.Entitlements;
import com.my365days.core.*;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;
import org.springframework.core.io.ClassPathResource;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

/** Built-in starting points: goals with measures and first actions, meant to be edited. */
@RestController
@RequestMapping("/api/starters")
public class StarterController {
    public record Measure(String title, int target, String unit) {}
    public record Aim(String title, int months, List<Measure> keyResults, List<String> tasks) {}
    public record Starter(String id, String title, String audience, List<Aim> goals) {}

    private final Db db;
    private final Current current;
    private final Entitlements entitlements;
    private final List<Starter> starters;

    StarterController(Db db, Current current, Entitlements entitlements, ObjectMapper json) {
        this.db = db;
        this.current = current;
        this.entitlements = entitlements;
        try (var in = new ClassPathResource("seed/starters.json").getInputStream()) {
            starters = json.readValue(in, new TypeReference<>() {});
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @GetMapping
    public List<Starter> list() {
        return starters;
    }

    /** Goals that already exist by name are skipped, so applying twice adds nothing. */
    @PostMapping("/{id}/apply")
    @Transactional
    public Map<String, Integer> apply(@PathVariable String id) {
        Starter s = starters.stream().filter(x -> x.id().equals(id)).findFirst().orElseThrow(() -> ApiException.notFound("No such template"));
        UUID ws = current.workspace();
        LocalDate today = LocalDate.now(ZoneId.of((String) db.one("select timezone from app_user where id = ?", current.user()).get("timezone")));
        int goals = 0, tasks = 0;
        for (Aim aim : s.goals()) {
            if (db.find("select 1 from goal where workspace_id = ? and lower(title) = lower(?) and status <> 'CANCELLED'", ws, aim.title()).isPresent()) continue;
            entitlements.requireGoalRoom(ws);
            UUID goal = UUID.randomUUID();
            db.update("insert into goal(id, workspace_id, title, level, start_date, due_date) values (?,?,?,?,?,?)", goal, ws, aim.title(),
                    aim.months() > 9 ? "YEAR" : aim.months() > 3 ? "HALF_YEAR" : "QUARTER", today, today.plusMonths(aim.months()).minusDays(1));
            goals++;
            for (Measure m : aim.keyResults())
                db.update("insert into key_result(id, goal_id, title, unit, target_value) values (?,?,?,?,?)", UUID.randomUUID(), goal, m.title(), m.unit(), m.target());
            int i = 0;
            for (String title : aim.tasks()) {
                // Two actions a week, so the first month is not all due at once.
                LocalDate from = today.plusWeeks(i++ / 2);
                db.update("insert into task(id, workspace_id, goal_id, title, start_date, due_date, estimate_min) values (?,?,?,?,?,?,45)",
                        UUID.randomUUID(), ws, goal, title, from, from.plusDays(6));
                tasks++;
            }
        }
        return Map.of("goals", goals, "tasks", tasks);
    }
}
