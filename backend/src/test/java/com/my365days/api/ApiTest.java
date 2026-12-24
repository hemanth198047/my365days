package com.my365days.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

/**
 * Runs the whole application against a real PostgreSQL database that may be thrown away.
 * Set TEST_DB_URL, TEST_DB_USER and TEST_DB_PASSWORD if the defaults do not fit.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.datasource.url=${TEST_DB_URL:jdbc:postgresql://localhost:5432/my365days_test}",
        "spring.datasource.username=${TEST_DB_USER:my365days}",
        "spring.datasource.password=${TEST_DB_PASSWORD:my365days}",
        "app.jwt-secret=test-only-secret-test-only-secret-1234"})
abstract class ApiTest {
    static final ObjectMapper JSON = new ObjectMapper();
    private final HttpClient http = HttpClient.newHttpClient();
    @LocalServerPort int port;

    record Reply(int status, String text) {
        JsonNode json() {
            try {
                return JSON.readTree(text);
            } catch (Exception e) {
                throw new AssertionError("Not JSON (" + status + "): " + text, e);
            }
        }
    }

    record User(String email, String password, String token, String refresh) {}

    Reply raw(String method, String path, String body, String token, Map<String, String> headers) {
        try {
            var r = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path));
            r.method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body));
            if (body != null && !headers.containsKey("Content-Type")) r.header("Content-Type", "application/json");
            if (token != null) r.header("Authorization", "Bearer " + token);
            // Each request looks like a different visitor, so the sign-in rate limit does not stop the tests.
            if (!headers.containsKey("X-Forwarded-For")) {
                var n = ThreadLocalRandom.current();
                r.header("X-Forwarded-For", "203." + n.nextInt(256) + "." + n.nextInt(256) + "." + n.nextInt(256));
            }
            headers.forEach(r::header);
            var res = http.send(r.build(), HttpResponse.BodyHandlers.ofString());
            return new Reply(res.statusCode(), res.body());
        } catch (Exception e) {
            throw new IllegalStateException(method + " " + path, e);
        }
    }

    Reply call(User u, String method, String path, Object body) {
        try {
            String text = body == null ? null : body instanceof String s ? s : JSON.writeValueAsString(body);
            return raw(method, path, text, u == null ? null : u.token(), Map.of());
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    JsonNode ok(User u, String method, String path, Object body) {
        Reply r = call(u, method, path, body);
        if (r.status() >= 300) throw new AssertionError(method + " " + path + " -> " + r.status() + " " + r.text());
        return r.text().isBlank() ? JSON.nullNode() : r.json();
    }

    User register() {
        String email = "t" + UUID.randomUUID().toString().substring(0, 12) + "@example.test";
        String password = "test-password-123";
        var t = ok(null, "POST", "/api/auth/register", Map.of("email", email, "password", password, "displayName", "Test"));
        return new User(email, password, t.get("accessToken").asText(), t.get("refreshToken").asText());
    }
}
