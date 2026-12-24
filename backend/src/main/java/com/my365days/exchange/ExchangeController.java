package com.my365days.exchange;

import com.my365days.core.*;
import com.my365days.planner.DayService;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/** Calendar files, CSV files and the month report. */
@RestController
@RequestMapping("/api")
public class ExchangeController {
    private static final SecureRandom RANDOM = new SecureRandom();

    private final Db db;
    private final Current current;
    private final DayService days;

    ExchangeController(Db db, Current current, DayService days) {
        this.db = db;
        this.current = current;
        this.days = days;
    }

    @GetMapping("/calendar/export")
    public ResponseEntity<byte[]> ics(@RequestParam LocalDate from, @RequestParam LocalDate to) {
        if (to.isBefore(from) || ChronoUnit.DAYS.between(from, to) > 366) throw ApiException.bad("Choose up to one year");
        UUID ws = current.workspace();
        return file("my365days.ics", "text/calendar", Ics.write(events(ws, from, to), Instant.now()));
    }

    /** A private address other calendars can subscribe to. Creating a new one stops the old one working. */
    @PostMapping("/calendar/feed")
    public Map<String, String> createFeed() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        db.update("""
                insert into calendar_feed(workspace_id, token_hash) values (?,?)
                on conflict (workspace_id) do update set token_hash = excluded.token_hash, created_at = now()""",
                current.workspace(), hash(token));
        return Map.of("path", "/api/calendar/feed/" + token);
    }

    @DeleteMapping("/calendar/feed")
    public void removeFeed() {
        db.update("delete from calendar_feed where workspace_id = ?", current.workspace());
    }

    @GetMapping("/calendar/feed/{token}")
    public ResponseEntity<byte[]> feed(@PathVariable String token) {
        UUID ws = (UUID) db.one("select workspace_id from calendar_feed where token_hash = ?", hash(token)).get("workspaceId");
        LocalDate today = LocalDate.now(zone(ws));
        return file("my365days.ics", "text/calendar", Ics.write(events(ws, today.minusDays(7), today.plusDays(45)), Instant.now()));
    }

    @PostMapping("/calendar/import")
    @Transactional
    public Map<String, Integer> importIcs(@RequestParam("file") MultipartFile upload) throws IOException {
        UUID ws = current.workspace();
        var parsed = Ics.parse(new String(upload.getBytes(), StandardCharsets.UTF_8), zone(ws));
        if (parsed.events().size() > 5000) throw ApiException.bad("That calendar has too many events");
        for (var e : parsed.events())
            db.update("""
                    insert into external_event(workspace_id, uid, title, starts_at, ends_at) values (?,?,?,?,?)
                    on conflict (workspace_id, uid) do update set title=excluded.title, starts_at=excluded.starts_at, ends_at=excluded.ends_at""",
                    ws, e.uid(), e.title(), e.start(), e.end());
        return Map.of("imported", parsed.events().size(), "skipped", parsed.skipped());
    }

    @GetMapping("/calendar/events")
    public List<Map<String, Object>> imported(@RequestParam LocalDate day) {
        UUID ws = current.workspace();
        ZoneId zone = zone(ws);
        return db.rows("select uid, title, starts_at, ends_at from external_event where workspace_id = ? and starts_at < ? and ends_at > ? order by starts_at",
                ws, day.plusDays(1).atStartOfDay(zone).toInstant(), day.atStartOfDay(zone).toInstant());
    }

    @DeleteMapping("/calendar/events")
    public void clearImported() {
        db.update("delete from external_event where workspace_id = ?", current.workspace());
    }

    @GetMapping("/csv/{what}")
    public ResponseEntity<byte[]> csv(@PathVariable String what) {
        UUID ws = current.workspace();
        List<String> header;
        String sql;
        switch (what) {
            case "tasks" -> {
                header = List.of("title", "status", "priority", "dueDate", "category", "notes");
                sql = "select title, status, priority, due_date, category, notes from task where workspace_id = ? order by due_date nulls last";
            }
            case "money" -> {
                header = List.of("day", "stream", "type", "amount", "note");
                sql = "select day, stream, type, amount, note from financial_entry where workspace_id = ? order by day";
            }
            case "schedule" -> {
                header = List.of("day", "startMin", "endMin", "category", "activity", "status", "actualMin");
                sql = "select day, start_min, end_min, category, activity, status, actual_min from time_block where workspace_id = ? order by day, start_min";
            }
            default -> throw ApiException.notFound("Unknown export");
        }
        return file(what + ".csv", "text/csv", Csv.write(header, db.rows(sql, ws)));
    }

    /** Columns: title, then optionally dueDate (YYYY-MM-DD), priority (1-5), category, notes. */
    @PostMapping("/csv/tasks")
    @Transactional
    public Map<String, Object> importTasks(@RequestParam("file") MultipartFile upload) throws IOException {
        UUID ws = current.workspace();
        var rows = Csv.read(new String(upload.getBytes(), StandardCharsets.UTF_8));
        if (rows.isEmpty() || rows.size() > 2001) throw ApiException.bad("Use a header row and at most 2000 tasks");
        List<String> head = rows.get(0).stream().map(h -> h.trim().toLowerCase(Locale.ROOT)).toList();
        if (!head.contains("title")) throw ApiException.bad("The file needs a 'title' column");
        int added = 0;
        List<String> problems = new ArrayList<>();
        for (int i = 1; i < rows.size(); i++) {
            var row = rows.get(i);
            java.util.function.Function<String, String> get = name -> {
                int at = head.indexOf(name);
                return at < 0 || at >= row.size() || row.get(at).isBlank() ? null : row.get(at).trim();
            };
            String title = get.apply("title");
            if (title == null) continue;
            try {
                String due = get.apply("duedate"), priority = get.apply("priority"), category = get.apply("category"), notes = get.apply("notes");
                int p = priority == null ? 3 : Integer.parseInt(priority);
                if (title.length() > 200 || p < 1 || p > 5 || (category != null && category.length() > 80) || (notes != null && notes.length() > 4000))
                    throw new IllegalArgumentException();
                LocalDate date = due == null ? null : LocalDate.parse(due);
                if (db.find("select 1 from task where workspace_id = ? and title = ? and due_date is not distinct from ?::date", ws, title, date).isPresent()) continue;
                db.update("insert into task(id, workspace_id, title, due_date, priority, category, notes) values (?,?,?,?,?,?,?)",
                        UUID.randomUUID(), ws, title, date, p, category, notes);
                added++;
            } catch (RuntimeException e) {
                if (e instanceof org.springframework.dao.DataAccessException) throw e;
                if (problems.size() < 20) problems.add("Row " + (i + 1) + " was not understood");
            }
        }
        return Map.of("added", added, "problems", problems);
    }

    @GetMapping("/reports/month")
    public Map<String, Object> month(@RequestParam int year, @RequestParam int month) {
        if (month < 1 || month > 12 || year < 1970 || year > 2200) throw ApiException.bad("Unknown month");
        UUID ws = current.workspace();
        LocalDate from = LocalDate.of(year, month, 1), to = from.plusMonths(1).minusDays(1);
        return Map.of(
                "categories", db.rows("""
                        select category, round(sum(end_min - start_min) / 60.0, 1) as planned,
                               round(coalesce(sum(case when status in ('COMPLETE','PARTIAL') then coalesce(actual_min, end_min - start_min) end),0) / 60.0, 1) as done
                        from time_block where workspace_id = ? and day between ? and ? group by category order by planned desc""", ws, from, to),
                "money", db.rows("select stream, type, sum(amount) as total from financial_entry where workspace_id = ? and day between ? and ? group by 1,2 order by 1,2", ws, from, to),
                "tasksDone", db.one("select count(*)::int as n from task where workspace_id = ? and status = 'DONE' and updated_at >= ? and updated_at < ?",
                        ws, from.atStartOfDay(zone(ws)).toInstant(), to.plusDays(1).atStartOfDay(zone(ws)).toInstant()).get("n"),
                "storedDays", db.one("select count(*)::int as n from planned_day where workspace_id = ? and day between ? and ?", ws, from, to).get("n"));
    }

    private List<Ics.Event> events(UUID ws, LocalDate from, LocalDate to) {
        ZoneId zone = zone(ws);
        List<Ics.Event> out = new ArrayList<>();
        for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1))
            for (var b : days.blocks(ws, d)) {
                if (((String) b.get("category")).toLowerCase(Locale.ROOT).startsWith("sleep")) continue;
                int start = (Integer) b.get("startMin"), end = (Integer) b.get("endMin");
                var midnight = d.atStartOfDay();
                out.add(new Ics.Event(d + "-" + start + "@my365days", (String) b.get("activity"),
                        midnight.plusMinutes(start).atZone(zone).toInstant(), midnight.plusMinutes(end).atZone(zone).toInstant()));
            }
        return out;
    }

    private ZoneId zone(UUID ws) {
        return ZoneId.of((String) db.one("select u.timezone from app_user u join workspace w on w.owner_id = u.id where w.id = ?", ws).get("timezone"));
    }

    private static ResponseEntity<byte[]> file(String name, String type, String body) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + name + "\"")
                .contentType(new MediaType(MediaType.parseMediaType(type), StandardCharsets.UTF_8))
                .body(body.getBytes(StandardCharsets.UTF_8));
    }

    private static String hash(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
