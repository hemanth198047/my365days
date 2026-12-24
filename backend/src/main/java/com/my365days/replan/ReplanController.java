package com.my365days.replan;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.my365days.core.*;
import com.my365days.planner.DayService;
import com.my365days.replan.Replanner.Block;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.LocalDate;
import java.util.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

/** Proposals change nothing until approved. Applying and undoing both refuse if the days changed in between. */
@RestController
@RequestMapping("/api/replan")
public class ReplanController {
    public record Request(@NotNull LocalDate day, @Min(0) @Max(1439) int startMin, @Min(1) @Max(1440) int endMin,
                          @NotBlank @Size(max = 200) String title) {}

    public record Choice(Set<UUID> leaveOut) {}

    private static final TypeReference<LinkedHashMap<String, List<Block>>> STATE = new TypeReference<>() {};

    private final Db db;
    private final Current current;
    private final DayService days;
    private final ObjectMapper json;

    ReplanController(Db db, Current current, DayService days, ObjectMapper json) {
        this.db = db;
        this.current = current;
        this.days = days;
        this.json = json;
    }

    @PostMapping
    @Transactional
    public Map<String, Object> propose(@Valid @RequestBody Request r) {
        if (r.endMin() <= r.startMin()) throw ApiException.bad("The end time must be after the start time");
        UUID ws = current.workspace();
        var input = new LinkedHashMap<LocalDate, List<Block>>();
        // A full week, so weekend buffer time can take weekday work.
        for (int i = 0; i < 7; i++) input.put(r.day().plusDays(i), blocks(ws, r.day().plusDays(i)));
        var result = Replanner.plan(input, r.startMin(), r.endMin(), r.title());
        var before = new LinkedHashMap<String, List<Block>>();
        var after = new LinkedHashMap<String, List<Block>>();
        input.forEach((day, list) -> {
            if (!list.equals(result.after().get(day))) {
                before.put(day.toString(), list);
                after.put(day.toString(), result.after().get(day));
            }
        });
        UUID id = UUID.randomUUID();
        db.update("insert into plan_change(id, workspace_id, title, explanation, before_state, after_state) values (?,?,?,?,?::jsonb,?::jsonb)",
                id, ws, r.title(), String.join("\n", result.explanation()), write(before), write(after));
        return Map.of("id", id, "explanation", result.explanation(), "before", before, "after", after);
    }

    @GetMapping
    public List<Map<String, Object>> history() {
        return db.rows("select id, created_at, title, status, explanation from plan_change where workspace_id = ? order by created_at desc limit 50",
                current.workspace());
    }

    @PostMapping("/{id}/approve")
    @Transactional
    public void approve(@PathVariable UUID id, @RequestBody(required = false) Choice choice) {
        if (choice != null && choice.leaveOut() != null && !choice.leaveOut().isEmpty()) leaveOut(id, choice.leaveOut());
        swap(id, "PROPOSED", "APPLIED", "before_state", "after_state");
    }

    @PostMapping("/{id}/undo")
    @Transactional
    public void undo(@PathVariable UUID id) {
        swap(id, "APPLIED", "UNDONE", "after_state", "before_state");
    }

    @PostMapping("/{id}/reject")
    public void reject(@PathVariable UUID id) {
        db.require(db.update("update plan_change set status = 'REJECTED' where id = ? and workspace_id = ? and status = 'PROPOSED'", id, current.workspace()));
    }

    /** Newly planned blocks the user does not want become free time before the proposal is applied. */
    private void leaveOut(UUID id, Set<UUID> unwanted) {
        UUID ws = current.workspace();
        var row = db.one("select after_state::text as s from plan_change where id = ? and workspace_id = ? and status = 'PROPOSED' for update", id, ws);
        var state = read((String) row.get("s"));
        state.replaceAll((day, list) -> list.stream().map(b -> unwanted.contains(b.id()) && "PLANNER".equals(b.source())
                ? new Block(b.id(), b.startMin(), b.endMin(), "Buffer", "Free time", null, null, null, false, "PLANNER", null) : b).toList());
        db.update("update plan_change set after_state = ?::jsonb where id = ?", write(state), id);
    }

    private void swap(UUID id, String fromStatus, String toStatus, String expected, String replacement) {
        UUID ws = current.workspace();
        // Column names are constants from this class, never request data.
        var row = db.one("select " + expected + "::text as expected, " + replacement + "::text as replacement from plan_change "
                + "where id = ? and workspace_id = ? and status = ? for update", id, ws, fromStatus);
        var want = read((String) row.get("expected"));
        var put = read((String) row.get("replacement"));
        want.forEach((day, list) -> {
            if (!same(blocks(ws, LocalDate.parse(day)), list))
                throw ApiException.conflict("The schedule for " + day + " changed since this proposal. Nothing was modified.");
        });
        put.forEach((day, list) -> {
            LocalDate date = LocalDate.parse(day);
            db.update("insert into planned_day(workspace_id, day) values (?,?) on conflict do nothing", ws, date);
            db.update("delete from time_block where workspace_id = ? and day = ?", ws, date);
            for (Block b : list)
                db.update("""
                        insert into time_block(id, workspace_id, day, start_min, end_min, category, activity, status, actual_note,
                          actual_min, locked, source, task_id)
                        values (?,?,?,?,?,?,?,?,?,?,?,?,(select id from task where id = ? and workspace_id = ?))""",
                        UUID.randomUUID(), ws, date, b.startMin(), b.endMin(), b.category(), b.activity(), b.status(), b.actualNote(),
                        b.actualMin(), b.locked(), b.source(), b.taskId(), ws);
        });
        db.update("update plan_change set status = ? where id = ?", toStatus, id);
    }

    /** Compares contents; ids of computed (not yet stored) days are ignored. */
    private static boolean same(List<Block> a, List<Block> b) {
        return a.stream().map(ReplanController::key).sorted().toList().equals(b.stream().map(ReplanController::key).sorted().toList());
    }

    private static String key(Block b) {
        return String.join("|", "" + b.startMin(), "" + b.endMin(), b.category(), b.activity(), "" + b.status(), "" + b.actualNote(),
                "" + b.actualMin(), "" + b.locked());
    }

    private List<Block> blocks(UUID ws, LocalDate day) {
        return days.blocks(ws, day).stream().map(m -> new Block((UUID) m.get("id"), (Integer) m.get("startMin"), (Integer) m.get("endMin"),
                (String) m.get("category"), (String) m.get("activity"), (String) m.get("status"), (String) m.get("actualNote"),
                (Integer) m.get("actualMin"), Boolean.TRUE.equals(m.get("locked")),
                "PREVIEW".equals(m.get("source")) ? "ROUTINE" : (String) m.get("source"), (UUID) m.get("taskId"))).toList();
    }

    private String write(Object o) {
        try {
            return json.writeValueAsString(o);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    private Map<String, List<Block>> read(String s) {
        try {
            return json.readValue(s, STATE);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }
}
