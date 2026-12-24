package com.my365days.api;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Map;
import org.junit.jupiter.api.Test;

class AccountTest extends ApiTest {
    private int login(String email, String password) {
        return call(null, "POST", "/api/auth/login", Map.of("email", email, "password", password)).status();
    }

    private int refresh(String token) {
        return call(null, "POST", "/api/auth/refresh", Map.of("refreshToken", token)).status();
    }

    @Test
    void signInNeedsTheRightPasswordAndIgnoresEmailCase() {
        User u = register();
        assertEquals(200, login(u.email().toUpperCase(), u.password()));
        assertEquals(401, login(u.email(), "wrong-password-1"));
        assertEquals(401, login("nobody@example.test", u.password()));
        assertEquals(409, call(null, "POST", "/api/auth/register",
                Map.of("email", u.email(), "password", "test-password-123", "displayName", "Again")).status());
    }

    @Test
    void aRefreshTokenWorksOnce() {
        User u = register();
        assertEquals(200, refresh(u.refresh()));
        assertEquals(401, refresh(u.refresh()));
    }

    @Test
    void signingOutAndChangingThePasswordEndSessions() {
        User u = register();
        assertEquals(200, call(null, "POST", "/api/auth/logout", Map.of("refreshToken", u.refresh())).status());
        assertEquals(401, refresh(u.refresh()));

        User v = register();
        ok(v, "POST", "/api/auth/password", Map.of("current", v.password(), "next", "another-password-9"));
        assertEquals(401, refresh(v.refresh()));
        assertEquals(401, login(v.email(), v.password()));
        assertEquals(200, login(v.email(), "another-password-9"));
    }

    @Test
    void repeatedSignInAttemptsFromOneAddressAreSlowedDown() {
        var from = Map.of("X-Forwarded-For", "198.51.100.7");
        int last = 0;
        // The count restarts each minute, so allow for one restart part way through.
        for (int i = 0; i < 45 && last != 429; i++)
            last = raw("POST", "/api/auth/login", "{\"email\":\"a@example.test\",\"password\":\"x\"}", null, from).status();
        assertEquals(429, last);
    }

    @Test
    void ordinaryUseIsNotSlowedDown() {
        User u = register();
        var from = Map.of("X-Forwarded-For", "198.51.100.9");
        for (int i = 0; i < 40; i++) assertEquals(200, raw("GET", "/api/auth/me", null, u.token(), from).status());
    }

    @Test
    void deletingAnAccountNeedsThePasswordAndRemovesIt() {
        User u = register();
        ok(u, "POST", "/api/tasks", Map.of("title", "to be removed"));
        assertEquals(400, call(u, "POST", "/api/account/delete", Map.of("password", "wrong-password-1")).status());
        ok(u, "POST", "/api/account/delete", Map.of("password", u.password()));
        assertEquals(401, login(u.email(), u.password()));
        assertEquals(401, call(u, "GET", "/api/tasks", null).status());
    }

    @Test
    void aChangeSentTwiceWithTheSameKeyIsAppliedOnce() {
        User u = register();
        var headers = Map.of("Idempotency-Key", "one-task");
        for (int i = 0; i < 3; i++) assertEquals(200, raw("POST", "/api/tasks", "{\"title\":\"once\"}", u.token(), headers).status());
        assertEquals(1, ok(u, "GET", "/api/tasks", null).size());
    }
}
