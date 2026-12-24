package com.my365days.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;

/** Money totals, file imports and private journal entries. */
@TestPropertySource(properties = "connect.token-key=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=")
class RecordsTest extends ApiTest {
    @Autowired JdbcTemplate jdbc;

    private Reply upload(User u, String path, String filename, String content) {
        String boundary = UUID.randomUUID().toString();
        String body = "--" + boundary + "\r\nContent-Disposition: form-data; name=\"file\"; filename=\"" + filename + "\"\r\n\r\n"
                + content + "\r\n--" + boundary + "--\r\n";
        return raw("POST", path, body, u.token(), Map.of("Content-Type", "multipart/form-data; boundary=" + boundary));
    }

    private double revenue(User u) {
        double sum = 0;
        for (var m : ok(u, "GET", "/api/analytics/year/2026", null).get("money")) sum += m.get("revenue").asDouble();
        return sum;
    }

    @Test
    void totalsFollowTheEntriesAndImportingTwiceAddsNothing() {
        User u = register();
        ok(u, "POST", "/api/finance/entries", Map.of("day", "2026-03-01", "stream", "Work", "type", "REVENUE", "amount", 10, "currency", "USD", "rate", 85));
        assertEquals(850, revenue(u));
        String csv = "date,amount,reference\n2026-03-02,100.50,a1\n2026-03-02,100.50,a1\nnot-a-date,5,x\n";
        var first = upload(u, "/api/imports/sales?stream=Shop", "s.csv", csv).json();
        assertEquals(2, first.get("added").asInt());
        assertEquals(1, first.get("problems").size());
        var second = upload(u, "/api/imports/sales?stream=Shop", "s.csv", csv).json();
        assertEquals(0, second.get("added").asInt());
        assertEquals(1051, revenue(u));
        String id = ok(u, "GET", "/api/finance/entries?year=2026", null).get(0).get("id").asText();
        ok(u, "DELETE", "/api/finance/entries/" + id, null);
        assertTrue(revenue(u) < 1051);
    }

    @Test
    void aHostileHealthFileIsRefused() {
        User u = register();
        var reply = upload(u, "/api/imports/health", "export.xml",
                "<?xml version=\"1.0\"?><!DOCTYPE x [<!ENTITY e SYSTEM \"file:///etc/hostname\">]><HealthData>&e;</HealthData>");
        assertEquals(400, reply.status(), reply.text());
    }

    @Test
    void journalTextIsNotStoredReadably() {
        User u = register();
        ok(u, "POST", "/api/modules/records/journal", Map.of("date", "2026-03-01", "name", "Day", "text", "journal-secret-words"));
        String id = ok(u, "GET", "/api/modules/records/journal", null).get(0).get("id").asText();
        assertFalse(jdbc.queryForObject("select data::text from module_record where id = ?::uuid", String.class, id).contains("journal-secret-words"));
        for (String path : List.of("/api/modules/records/journal", "/api/account/export"))
            assertTrue(call(u, "GET", path, null).text().contains("journal-secret-words"), path);
    }
}
