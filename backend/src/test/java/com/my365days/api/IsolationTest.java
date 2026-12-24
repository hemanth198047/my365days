package com.my365days.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** One account must not be able to read, change or delete what belongs to another, even knowing its ids. */
class IsolationTest extends ApiTest {
    private static final String SECRET = "owner-private-marker";

    private String id(User u, String path, Object body) {
        return ok(u, "POST", path, body).get("id").asText();
    }

    private ObjectNode export(User u) {
        var e = (ObjectNode) ok(u, "GET", "/api/account/export", null);
        e.remove("audit_event");
        return e;
    }

    @Test
    void anotherAccountCannotTouchMyData() {
        User owner = register(), other = register();
        String goal = id(owner, "/api/goals", Map.of("title", SECRET, "level", "YEAR", "startDate", "2026-01-01", "dueDate", "2026-12-31"));
        String second = id(owner, "/api/goals", Map.of("title", SECRET + " 2", "level", "YEAR"));
        String task = id(owner, "/api/tasks", Map.of("title", SECRET, "goalId", goal));
        String next = id(owner, "/api/tasks", Map.of("title", SECRET + " 2"));
        ok(owner, "POST", "/api/goals/" + goal + "/milestones", Map.of("title", SECRET));
        ok(owner, "POST", "/api/goals/" + goal + "/key-results", Map.of("title", SECRET, "startValue", 0, "targetValue", 10, "currentValue", 1));
        ok(owner, "POST", "/api/goals/" + goal + "/risks", Map.of("title", SECRET, "likelihood", 1, "impact", 1));
        ok(owner, "POST", "/api/goals/" + goal + "/evidence", Map.of("note", SECRET));
        var tracking = ok(owner, "GET", "/api/goals/" + goal + "/tracking", null);
        var extras = ok(owner, "GET", "/api/goals/" + goal + "/extras", null);
        String milestone = extras.get("milestones").get(0).get("id").asText();
        String keyResult = tracking.get("keyResults").get(0).get("id").asText();
        String risk = tracking.get("risks").get(0).get("id").asText();
        String evidence = tracking.get("evidence").get(0).get("id").asText();
        String profile = id(owner, "/api/profiles", Map.of("name", SECRET, "roleType", "CUSTOM", "sleepTargetHours", 7));
        ok(owner, "POST", "/api/finance/entries", Map.of("day", "2026-03-01", "stream", SECRET, "type", "REVENUE", "amount", 100));
        String entry = ok(owner, "GET", "/api/finance/entries?year=2026", null).get(0).get("id").asText();
        ok(owner, "POST", "/api/modules/records/risk", Map.of("name", SECRET, "state", "Open"));
        String record = ok(owner, "GET", "/api/modules/records/risk", null).get(0).get("id").asText();
        var routines = ok(owner, "GET", "/api/routines", null);
        String routine = routines.get(0).get("id").asText();

        var before = export(owner);
        var mine = List.of(goal, second, task, next, milestone, keyResult, risk, evidence, profile, entry, record, routine);
        var problems = new ArrayList<String>();

        record Attempt(String method, String path, Object body) {}
        var attempts = new ArrayList<Attempt>();
        var goalBody = Map.of("title", "taken", "level", "YEAR");
        var keyBody = Map.of("title", "taken", "startValue", 0, "targetValue", 1, "currentValue", 1);
        var riskBody = Map.of("title", "taken", "likelihood", 3, "impact", 3);
        for (String g : List.of(goal, second)) {
            attempts.add(new Attempt("PUT", "/api/goals/" + g, goalBody));
            attempts.add(new Attempt("DELETE", "/api/goals/" + g, null));
            for (String view : List.of("tracking", "extras", "plan", "feasibility", "breakdown", "template"))
                attempts.add(new Attempt("GET", "/api/goals/" + g + "/" + view, null));
            attempts.add(new Attempt("POST", "/api/goals/" + g + "/key-results", keyBody));
            attempts.add(new Attempt("POST", "/api/goals/" + g + "/risks", riskBody));
            attempts.add(new Attempt("POST", "/api/goals/" + g + "/evidence", Map.of("note", "taken")));
            attempts.add(new Attempt("POST", "/api/goals/" + g + "/milestones", Map.of("title", "taken")));
        }
        attempts.add(new Attempt("POST", "/api/goals/" + goal + "/depends-on/" + second, null));
        attempts.add(new Attempt("PUT", "/api/goals/" + goal + "/key-results/" + keyResult, keyBody));
        attempts.add(new Attempt("DELETE", "/api/goals/" + goal + "/key-results/" + keyResult, null));
        attempts.add(new Attempt("PUT", "/api/goals/" + goal + "/risks/" + risk, riskBody));
        attempts.add(new Attempt("DELETE", "/api/goals/" + goal + "/risks/" + risk, null));
        attempts.add(new Attempt("PUT", "/api/goals/" + goal + "/milestones/" + milestone, Map.of("title", "taken", "done", true)));
        attempts.add(new Attempt("DELETE", "/api/goals/" + goal + "/milestones/" + milestone, null));
        attempts.add(new Attempt("DELETE", "/api/goals/" + goal + "/evidence/" + evidence, null));
        attempts.add(new Attempt("POST", "/api/tasks", Map.of("title", "taken", "goalId", goal)));
        attempts.add(new Attempt("PUT", "/api/tasks/" + task, Map.of("title", "taken")));
        attempts.add(new Attempt("GET", "/api/tasks/" + task + "/why", null));
        attempts.add(new Attempt("POST", "/api/tasks/" + task + "/depends-on/" + next, null));
        attempts.add(new Attempt("DELETE", "/api/tasks/" + task, null));
        attempts.add(new Attempt("PUT", "/api/profiles/" + profile, Map.of("name", "taken", "roleType", "CUSTOM", "sleepTargetHours", 7)));
        attempts.add(new Attempt("GET", "/api/profiles/" + profile + "/advice", null));
        attempts.add(new Attempt("DELETE", "/api/profiles/" + profile, null));
        attempts.add(new Attempt("POST", "/api/finance/entries", Map.of("day", "2026-03-01", "stream", "x", "type", "REVENUE", "amount", 1, "goalId", goal)));
        attempts.add(new Attempt("DELETE", "/api/finance/entries/" + entry, null));
        attempts.add(new Attempt("PUT", "/api/modules/records/risk/" + record, Map.of("name", "taken", "state", "Open")));
        attempts.add(new Attempt("DELETE", "/api/modules/records/risk/" + record, null));
        attempts.add(new Attempt("GET", "/api/routines/" + routine + "/blocks", null));
        attempts.add(new Attempt("POST", "/api/routines/" + routine + "/blocks", List.of()));

        for (var a : attempts) {
            var r = call(other, a.method(), a.path(), a.body());
            if (r.status() < 400 || r.status() >= 500) problems.add(a.method() + " " + a.path() + " -> " + r.status());
            if (r.text().contains(SECRET)) problems.add("leaked by " + a.method() + " " + a.path());
        }

        // Nothing listed to the other account may mention the owner's records.
        var lists = new LinkedHashMap<String, String>();
        for (String path : List.of("/api/goals", "/api/tasks", "/api/profiles", "/api/modules/records/risk", "/api/search?q=owner",
                "/api/finance/entries?year=2026", "/api/account/export", "/api/analytics/trends", "/api/coach/neglected"))
            lists.put(path, call(other, "GET", path, null).text());
        lists.forEach((path, text) -> {
            assertFalse(text.contains(SECRET), path + " leaked a title");
            mine.forEach(i -> { if (!i.equals(routine)) assertFalse(text.contains(i), path + " leaked an id"); });
        });

        assertEquals("", String.join("\n", problems));
        assertEquals(before, export(owner), "the owner's data changed");
        assertTrue(before.toString().contains(SECRET));
    }
}
