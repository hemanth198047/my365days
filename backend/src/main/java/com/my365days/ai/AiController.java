package com.my365days.ai;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.my365days.core.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.LocalDate;
import java.util.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/ai")
public class AiController {
    public record Settings(@NotNull Set<String> shared, @Min(0) @Max(1000) int dailyRequests,
                           @Min(0) @Max(100_000_000) long monthlyTokens, @NotBlank @Size(max = 80) String coachingStyle) {}
    public record Chat(@NotBlank @Size(max = 4000) String message) {}
    public record Memory(@NotBlank @Size(max = 80) String topic, @NotBlank @Size(max = 2000) String content, boolean enabled) {}
    public record Decompose(@NotNull UUID goalId, @DecimalMin("0.5") @DecimalMax("80") double hoursPerWeek,
                            @Size(max = 2000) String constraints, boolean useAi) {}

    private final Db db;
    private final Current current;
    private final AiService ai;
    private final LlmClient llm;
    private final com.my365days.planner.PlannerController planner;
    private final ObjectMapper json;

    AiController(Db db, Current current, AiService ai, LlmClient llm, ObjectMapper json, com.my365days.planner.PlannerController planner) {
        this.planner = planner;
        this.db = db;
        this.current = current;
        this.ai = ai;
        this.llm = llm;
        this.json = json;
    }

    @GetMapping
    public Map<String, Object> status() {
        UUID ws = current.workspace();
        var s = ai.settings(ws);
        Map<String, Object> usage = new LinkedHashMap<>(ai.usage(ws));
        usage.put("estimatedMonthCost", ai.monthCost(ws));
        return Map.of("configured", llm.configured(), "provider", llm.configured() ? llm.provider : "", "model", llm.configured() ? llm.model : "",
                "categories", AiService.CATEGORIES, "shared", ai.shared(ws).stream().filter(x -> !x.isEmpty()).toList(),
                "dailyRequests", s.get("dailyRequests"), "monthlyTokens", s.get("monthlyTokens"), "coachingStyle", s.get("coachingStyle"),
                "usage", usage);
    }

    @PutMapping("/settings")
    public void settings(@Valid @RequestBody Settings s) {
        UUID ws = current.workspace();
        ai.settings(ws);
        if (!AiService.CATEGORIES.containsAll(s.shared())) throw ApiException.bad("Unknown data category");
        if (!ai.shared(ws).equals(new LinkedHashSet<>(s.shared())))
            db.update("insert into consent_event(id, workspace_id, kind, detail) values (?,?,'AI_SHARING',?)",
                    UUID.randomUUID(), ws, s.shared().isEmpty() ? "nothing" : String.join(", ", new TreeSet<>(s.shared())));
        db.update("update ai_settings set shared=?, daily_requests=?, monthly_tokens=?, coaching_style=? where workspace_id=?",
                String.join(",", s.shared()), s.dailyRequests(), s.monthlyTokens(), s.coachingStyle(), ws);
    }

    /** Shows exactly what would be sent with a request. */
    @GetMapping("/context")
    public Map<String, String> context() {
        return Map.of("context", ai.context(current.workspace()));
    }

    @GetMapping("/messages")
    public List<Map<String, Object>> messages() {
        return db.rows("select * from (select id, at, role, content from ai_message where workspace_id = ? order by at desc limit 60) m order by at", current.workspace());
    }

    @DeleteMapping("/messages")
    public void clear() {
        db.update("delete from ai_message where workspace_id = ?", current.workspace());
    }

    @PostMapping("/chat")
    public Map<String, String> chat(@Valid @RequestBody Chat c) {
        UUID ws = current.workspace();
        List<LlmClient.Message> history = new ArrayList<>();
        var recent = db.rows("select role, content from ai_message where workspace_id = ? order by at desc limit 10", ws);
        for (int i = recent.size() - 1; i >= 0; i--)
            history.add(new LlmClient.Message((String) recent.get(i).get("role"), (String) recent.get(i).get("content")));
        history.add(new LlmClient.Message("user", c.message()));
        String reply = ai.ask(ws, "chat", ai.systemPrompt(ws) + "\n" + ai.context(ws), history);
        // Stored only after a successful reply, so the history stays in alternating order.
        for (var m : List.of(Map.entry("user", c.message()), Map.entry("assistant", reply)))
            db.update("insert into ai_message(id, workspace_id, role, content) values (?,?,?,?)", UUID.randomUUID(), ws, m.getKey(), m.getValue());
        return Map.of("reply", reply);
    }

    @GetMapping("/memory")
    public List<Map<String, Object>> memory() {
        return db.rows("select id, topic, content, enabled, updated_at from ai_memory where workspace_id = ? order by topic, updated_at", current.workspace());
    }

    @PostMapping("/memory")
    public void remember(@Valid @RequestBody Memory m) {
        db.update("insert into ai_memory(id, workspace_id, topic, content, enabled) values (?,?,?,?,?)",
                UUID.randomUUID(), current.workspace(), m.topic(), m.content(), m.enabled());
    }

    @PutMapping("/memory/{id}")
    public void correct(@PathVariable UUID id, @Valid @RequestBody Memory m) {
        db.require(db.update("update ai_memory set topic=?, content=?, enabled=?, updated_at=now() where id=? and workspace_id=?",
                m.topic(), m.content(), m.enabled(), id, current.workspace()));
    }

    @DeleteMapping("/memory/{id}")
    public void forget(@PathVariable UUID id) {
        db.require(db.update("delete from ai_memory where id=? and workspace_id=?", id, current.workspace()));
    }

    @PostMapping("/decompose")
    public Map<String, Object> decompose(@Valid @RequestBody Decompose d) {
        UUID ws = current.workspace();
        var goal = db.one("select title, description, success_criteria, constraint_note, start_date, due_date from goal where id=? and workspace_id=?", d.goalId(), ws);
        LocalDate from = goal.get("startDate") != null && ((LocalDate) goal.get("startDate")).isAfter(LocalDate.now()) ? (LocalDate) goal.get("startDate") : LocalDate.now();
        LocalDate to = goal.get("dueDate") != null && !((LocalDate) goal.get("dueDate")).isBefore(from) ? (LocalDate) goal.get("dueDate") : from.plusYears(1).minusDays(1);
        PlanProposal plan;
        if (d.useAi()) {
            String ask = """
                    Break this goal into steps and first actions. Reply with JSON only:
                    {"summary": "...", "assumptions": ["..."], "risks": ["..."],
                     "goals": [{"level": "QUARTER|MONTH|WEEK", "title": "...", "successCriteria": "...", "startDate": "YYYY-MM-DD", "dueDate": "YYYY-MM-DD"}],
                     "tasks": [{"title": "...", "startDate": "YYYY-MM-DD", "dueDate": "YYYY-MM-DD", "estimateMin": 45}]}
                    All dates must be between %s and %s. At most 24 goals and 40 tasks. Tasks are the actions for the first four weeks: each one specific, startable in one sitting, and together about hoursPerWeek hours a week. Include rest and contingency time. Say in "risks" if the hours look too few or too many.
                    <records>
                    goal=%s; details=%s; success=%s; constraints=%s %s; hoursPerWeek=%s
                    </records>""".formatted(from, to, safe(goal.get("title")), safe(goal.get("description")), safe(goal.get("successCriteria")),
                    safe(goal.get("constraintNote")), safe(d.constraints()), d.hoursPerWeek());
            String reply = ai.ask(ws, "decompose", ai.systemPrompt(ws) + "\n" + ai.context(ws), List.of(new LlmClient.Message("user", ask)));
            plan = PlanProposal.parse(reply, json, from, to);
        } else {
            plan = PlanProposal.template((String) goal.get("title"), from, to, d.hoursPerWeek());
        }
        // Checked by calculation, not by the model: how much open time the schedule actually has.
        double open = planner.weeklyCapacity(ws, from) / 60.0;
        if (d.hoursPerWeek() > open) {
            List<String> risks = new ArrayList<>(plan.risks());
            risks.add(0, "You asked for %.1f hours a week, but your schedule has about %.1f open. Free some time or lower the hours.".formatted(d.hoursPerWeek(), open));
            plan = new PlanProposal(plan.summary(), plan.assumptions(), risks, plan.goals(), plan.tasks());
        }
        UUID id = UUID.randomUUID();
        try {
            db.update("insert into ai_proposal(id, workspace_id, goal_id, generator, plan) values (?,?,?,?,?::jsonb)",
                    id, ws, d.goalId(), d.useAi() ? llm.model : "template", json.writeValueAsString(plan));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
        return Map.of("id", id, "plan", plan);
    }

    /** Adds only the items the user kept. */
    @PostMapping("/proposals/{id}/approve")
    @Transactional
    public Map<String, Integer> approve(@PathVariable UUID id, @RequestBody PlanProposal chosen) {
        UUID ws = current.workspace();
        var row = db.one("select goal_id from ai_proposal where id=? and workspace_id=? and status='PROPOSED' for update", id, ws);
        UUID parent = (UUID) row.get("goalId");
        if (chosen.goals() == null || chosen.tasks() == null || chosen.goals().size() > 40 || chosen.tasks().size() > 60)
            throw ApiException.bad("Invalid selection");
        for (var g : chosen.goals()) {
            if (!List.of("HALF_YEAR", "QUARTER", "MONTH", "WEEK").contains(g.level()) || g.title() == null || g.title().isBlank() || g.title().length() > 200)
                throw ApiException.bad("Invalid step");
            db.update("insert into goal(id, workspace_id, parent_id, title, level, success_criteria, start_date, due_date) values (?,?,?,?,?,?,?,?)",
                    UUID.randomUUID(), ws, parent, g.title(), g.level(), g.successCriteria(), g.startDate(), g.dueDate());
        }
        for (var t : chosen.tasks()) {
            if (t.title() == null || t.title().isBlank() || t.title().length() > 300) throw ApiException.bad("Invalid task");
            if (t.estimateMin() != null && (t.estimateMin() < 5 || t.estimateMin() > 480)) throw ApiException.bad("Invalid task");
            db.update("insert into task(id, workspace_id, goal_id, title, start_date, due_date, estimate_min) values (?,?,?,?,?,?,?)",
                    UUID.randomUUID(), ws, parent, t.title(), t.startDate(), t.dueDate(), t.estimateMin());
        }
        db.update("update ai_proposal set status='APPROVED' where id=?", id);
        return Map.of("goals", chosen.goals().size(), "tasks", chosen.tasks().size());
    }

    /** Drafts review text from records; the user edits and saves it on the Reviews page. */
    @PostMapping("/summary")
    public Map<String, String> summary(@RequestBody List<@Size(max = 500) String> evidence) {
        if (evidence.size() > 40) throw ApiException.bad("Too much to summarise");
        UUID ws = current.workspace();
        if (!ai.shared(ws).contains("reviews")) throw ApiException.bad("Allow 'reviews' under AI settings first");
        String ask = "Summarise this period in at most 120 words, then give one next action.\n<records>\n" + safe(String.join("\n", evidence)) + "\n</records>";
        return Map.of("summary", ai.ask(ws, "summary", ai.systemPrompt(ws), List.of(new LlmClient.Message("user", ask))));
    }

    private static String safe(Object o) {
        return o == null ? "" : o.toString().replace("<", "‹").replace(">", "›");
    }
}
