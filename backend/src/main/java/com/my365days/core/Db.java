package com.my365days.core;

import java.sql.Date;
import java.sql.Time;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.*;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** Thin JDBC helper. Rows come back with camelCase keys and java.time values. */
@Component
public class Db {
    private final JdbcClient jdbc;

    public Db(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public List<Map<String, Object>> rows(String sql, Object... params) {
        return jdbc.sql(sql).params(bind(params)).query().listOfRows().stream().map(Db::camel).toList();
    }

    public Optional<Map<String, Object>> find(String sql, Object... params) {
        return rows(sql, params).stream().findFirst();
    }

    /** Fetches one row or fails with 404. Callers scope the query by workspace, so foreign ids also 404. */
    public Map<String, Object> one(String sql, Object... params) {
        return find(sql, params).orElseThrow(() -> ApiException.notFound("Not found"));
    }

    public int update(String sql, Object... params) {
        return jdbc.sql(sql).params(bind(params)).update();
    }

    public void require(int updatedRows) {
        if (updatedRows == 0) throw ApiException.notFound("Not found");
    }

    private static List<Object> bind(Object[] params) {
        List<Object> out = new ArrayList<>(params.length);
        for (Object p : params) out.add(p instanceof Instant i ? i.atOffset(ZoneOffset.UTC) : p instanceof Enum<?> e ? e.name() : p);
        return out;
    }

    private static Map<String, Object> camel(Map<String, Object> row) {
        Map<String, Object> out = new LinkedHashMap<>();
        row.forEach((k, v) -> {
            StringBuilder key = new StringBuilder();
            boolean up = false;
            for (char c : k.toCharArray()) {
                if (c == '_') up = true;
                else { key.append(up ? Character.toUpperCase(c) : c); up = false; }
            }
            Object value = v instanceof Date d ? d.toLocalDate()
                    : v instanceof Timestamp t ? t.toInstant()
                    : v instanceof Time t ? t.toLocalTime() : v;
            out.put(key.toString(), value);
        });
        return out;
    }
}
