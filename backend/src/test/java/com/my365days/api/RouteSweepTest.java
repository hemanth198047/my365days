package com.my365days.api;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

/** Every route the application publishes, so a new one is covered without editing this test. */
class RouteSweepTest extends ApiTest {
    @Autowired @Qualifier("requestMappingHandlerMapping") RequestMappingHandlerMapping mappings;

    private static final List<String> PUBLIC = List.of("/api/auth/register", "/api/auth/login", "/api/auth/refresh",
            "/api/auth/logout", "/api/health", "/api/auth/forgot", "/api/auth/reset", "/api/auth/verify",
            "/api/billing/webhook", "/api/calendar/feed/{token}");

    private record Route(String method, String pattern) {}

    private List<Route> routes() {
        var out = new ArrayList<Route>();
        mappings.getHandlerMethods().keySet().forEach(info -> info.getMethodsCondition().getMethods().forEach(m ->
                info.getPatternValues().stream().filter(p -> p.startsWith("/api/"))
                        .forEach(p -> out.add(new Route(m.name(), p)))));
        return out;
    }

    private static String fill(String pattern, String id, String day, String year, String word) {
        return Pattern.compile("\\{(\\w+)}").matcher(pattern).replaceAll(m -> switch (m.group(1)) {
            case "day", "start" -> day;
            case "year" -> year;
            case "startMin" -> "600";
            case "type" -> "risk";
            case "what" -> "tasks";
            case "command" -> "today";
            case "area" -> "business";
            case "provider" -> "GOOGLE";
            case "store" -> "APPLE";
            default -> word == null ? id : word;
        });
    }

    @Test
    void signedOutCallersAreRefused() {
        var wrong = new ArrayList<String>();
        for (Route r : routes()) {
            if (PUBLIC.contains(r.pattern())) continue;
            var reply = call(null, r.method(), fill(r.pattern(), "00000000-0000-0000-0000-000000000000", "2026-01-05", "2026", null), null);
            if (reply.status() != 401) wrong.add(r.method() + " " + r.pattern() + " -> " + reply.status());
        }
        assertEquals("", String.join("\n", wrong));
    }

    @Test
    void badInputNeverCausesAServerError() {
        var bodies = new String[] {null, "", "{}", "[]", "null", "{broken",
                "{\"title\":null,\"name\":\"x\",\"type\":\"zzz\",\"date\":\"nope\",\"amount\":-1}",
                "{\"title\":\"" + "x".repeat(5000) + "\",\"name\":\"" + "x".repeat(5000) + "\",\"text\":\"" + "x".repeat(5000) + "\"}"};
        String[][] paths = {
                {"00000000-0000-0000-0000-000000000000", "2026-01-05", "2026", null},
                {"x", "not-a-date", "abc", "zzz"},
                {"00000000-0000-0000-0000-000000000000", "+999999999-12-31", "999999999", null}};
        var failures = new java.util.LinkedHashSet<String>();
        User user = register();
        for (Route r : routes()) {
            // These would end the session the sweep is using.
            if (r.pattern().equals("/api/account/delete") || r.pattern().equals("/api/auth/password")) continue;
            for (String[] p : paths) {
                String path = fill(r.pattern(), p[0], p[1], p[2], p[3]);
                for (String body : r.method().equals("GET") ? new String[] {null} : bodies) {
                    var reply = call(user, r.method(), path, body);
                    if (reply.status() >= 500)
                        failures.add(r.method() + " " + r.pattern() + " [" + p[1] + "] body " + (body == null ? "-" : body.substring(0, Math.min(40, body.length()))) + " -> " + reply.status());
                }
                var queried = call(user, r.method(), path + "?from=nope&to=nope&year=abc&q=%00&start=x&period=zzz&kind=zzz&stream=zzz", null);
                if (queried.status() >= 500) failures.add(r.method() + " " + r.pattern() + " bad query -> " + queried.status());
            }
        }
        assertEquals("", String.join("\n", failures));
    }
}
