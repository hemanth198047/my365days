package com.my365days.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class FamilyTest extends ApiTest {
    private User join(User parent, String role) {
        String code = ok(parent, "POST", "/api/family/invites", Map.of("role", role, "guardianConsent", true)).get("code").asText();
        User u = register();
        ok(u, "POST", "/api/family/join", Map.of("code", code, "displayName", role));
        assertEquals(409, call(u, "POST", "/api/family/join", Map.of("code", code, "displayName", "again")).status());
        assertEquals(400, call(register(), "POST", "/api/family/join", Map.of("code", code, "displayName", "reuse")).status());
        return u;
    }

    private User parent() {
        User u = register();
        ok(u, "POST", "/api/family", Map.of("name", "Home", "displayName", "Parent"));
        return u;
    }

    private int entry(User u, String path) {
        return call(u, "POST", path, Map.of("day", "2026-03-01", "stream", "Pocket", "type", "REVENUE", "amount", 5)).status();
    }

    @Test
    void aChildStartsWithoutAiOrMoneyAndCannotChangeThat() {
        User parent = parent(), child = join(parent, "CHILD");
        assertEquals(403, entry(child, "/api/finance/entries"));
        assertEquals(403, call(child, "POST", "/api/ai/chat", Map.of("message", "hello")).status());
        assertEquals(403, call(child, "GET", "/api/family/controls", null).status());
        assertEquals(403, call(child, "POST", "/api/family/invites", Map.of("role", "ADULT", "guardianConsent", false)).status());
        assertEquals(403, call(child, "GET", "/api/family/budget?year=2026&month=3", null).status());
        String id = ok(parent, "GET", "/api/family/controls", null).get(0).get("id").asText();
        ok(parent, "PUT", "/api/family/controls/" + id, Map.of("aiAllowed", false, "moneyAllowed", true));
        assertEquals(200, entry(child, "/api/finance/entries"));
    }

    /** The server reads %66 as f, so a check on the address has to as well. */
    @Test
    void writingAnAddressDifferentlyDoesNotAvoidTheChecks() {
        User child = join(parent(), "CHILD");
        assertEquals(403, entry(child, "/api/%66inance/entries"));
        assertEquals(403, call(child, "POST", "/api/%61i/chat", Map.of("message", "hello")).status());

        var from = Map.of("X-Forwarded-For", "198.51.100.8");
        int last = 0;
        // The count restarts each minute, so allow for one restart part way through.
        for (int i = 0; i < 45 && last != 429; i++)
            last = raw("POST", "/api/%61uth/login", "{\"email\":\"a@example.test\",\"password\":\"x\"}", null, from).status();
        assertEquals(429, last);
    }

    @Test
    void oneFamilyCannotTouchAnother() {
        User mine = parent(), theirs = parent(), child = join(mine, "CHILD");
        ok(mine, "POST", "/api/family/items", Map.of("kind", "NOTE", "title", "our-private-note"));
        String item = ok(mine, "GET", "/api/family/items?kind=NOTE", null).get(0).get("id").asText();
        String member = ok(mine, "GET", "/api/family/controls", null).get(0).get("id").asText();
        assertEquals(404, call(theirs, "PATCH", "/api/family/items/" + item, Map.of("done", true)).status());
        assertEquals(404, call(theirs, "DELETE", "/api/family/items/" + item, null).status());
        assertEquals(404, call(theirs, "DELETE", "/api/family/members/" + member, null).status());
        assertEquals(404, call(theirs, "PUT", "/api/family/controls/" + member, Map.of("aiAllowed", true, "moneyAllowed", true)).status());
        assertFalse(call(theirs, "GET", "/api/family/items?kind=NOTE", null).text().contains("our-private-note"));
        ok(child, "GET", "/api/family", null);
    }

    @Test
    void aParentWhoMadeAndReceivedItemsCanStillDeleteTheirAccount() {
        User parent = parent(), adult = join(parent, "ADULT");
        for (String who : List.of("NOTE", "SHOPPING")) ok(parent, "POST", "/api/family/items", Map.of("kind", who, "title", who));
        ok(adult, "POST", "/api/family/expenses", Map.of("day", "2026-03-01", "category", "Food", "amount", 10));
        ok(parent, "POST", "/api/account/delete", Map.of("password", parent.password()));
        assertEquals("ADMIN", ok(adult, "GET", "/api/family", null).get("me").get("role").asText());
    }
}
