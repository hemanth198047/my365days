package com.my365days.modules;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.my365days.core.*;
import com.my365days.exchange.Csv;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.util.*;
import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/** Files from outside: a point-of-sale export, and health data as CSV or an Apple Health export. */
@RestController
@RequestMapping("/api/imports")
public class ImportsController {
    private final Db db;
    private final Current current;
    private final ObjectMapper json;

    ImportsController(Db db, Current current, ObjectMapper json) {
        this.db = db;
        this.current = current;
        this.json = json;
    }

    /** Columns: date (YYYY-MM-DD), amount, and optionally reference. Importing the same file again adds nothing. */
    @PostMapping("/sales")
    @Transactional
    public Map<String, Object> sales(@RequestParam("file") MultipartFile file, @RequestParam String stream) throws IOException {
        if (stream.isBlank() || stream.length() > 80) throw ApiException.bad("Name the income stream");
        var rows = table(file, "date", "amount");
        int added = 0, skipped = 0;
        List<String> problems = new ArrayList<>();
        Map<String, Integer> seen = new HashMap<>();
        for (int i = 0; i < rows.size(); i++) {
            var r = rows.get(i);
            try {
                LocalDate day = LocalDate.parse(r.get("date"));
                BigDecimal amount = new BigDecimal(r.get("amount"));
                if (amount.signum() < 0 || amount.precision() - amount.scale() > 12 || amount.scale() > 2) throw new IllegalArgumentException();
                String ref = r.getOrDefault("reference", "");
                String identity = stream + "|" + day + "|" + amount.stripTrailingZeros().toPlainString() + "|" + ref;
                // Two equal sales on one day are both kept: the key counts repeats within the file.
                String key = "pos:" + hash(identity + "|" + seen.merge(identity, 1, Integer::sum));
                int n = db.update("""
                        insert into financial_entry(id, workspace_id, day, stream, type, amount, note, import_key)
                        values (?,?,?,?,'REVENUE',?,?,?) on conflict (workspace_id, import_key) where import_key is not null do nothing""",
                        UUID.randomUUID(), current.workspace(), day, stream.trim(), amount, ref.isEmpty() ? "Sales import" : ref, key);
                if (n == 1) added++;
                else skipped++;
            } catch (RuntimeException e) {
                if (e instanceof org.springframework.dao.DataAccessException) throw e;
                problems.add("Line " + (i + 2) + " was not understood");
            }
        }
        return Map.of("added", added, "alreadyThere", skipped, "problems", problems.stream().limit(10).toList());
    }

    /** CSV columns: date, then any of sleepHours, activeMin, water. An .xml file is read as an Apple Health export. */
    @PostMapping("/health")
    @Transactional
    public Map<String, Integer> health(@RequestParam("file") MultipartFile file) throws IOException {
        Map<LocalDate, Map<String, Double>> days = new TreeMap<>();
        if (Optional.ofNullable(file.getOriginalFilename()).orElse("").toLowerCase(Locale.ROOT).endsWith(".xml")) {
            try (InputStream in = file.getInputStream()) {
                appleHealth(in, days);
            }
        } else {
            for (var r : table(file, "date")) {
                try {
                    var values = days.computeIfAbsent(LocalDate.parse(r.get("date")), d -> new HashMap<>());
                    for (String[] f : new String[][]{{"sleephours", "sleepHours", "24"}, {"activemin", "activeMin", "1440"}, {"water", "water", "50"}}) {
                        String v = r.get(f[0]);
                        if (v == null || v.isBlank()) continue;
                        double n = Double.parseDouble(v);
                        if (n >= 0 && n <= Double.parseDouble(f[2])) values.put(f[1], n);
                    }
                } catch (RuntimeException e) {
                    throw ApiException.bad("Dates must be YYYY-MM-DD and values must be numbers");
                }
            }
        }
        int added = 0, updated = 0;
        for (var e : days.entrySet()) {
            if (e.getValue().isEmpty()) continue;
            Map<String, Object> data = new LinkedHashMap<>(e.getValue());
            data.put("date", e.getKey().toString());
            // Imported values fill the day's log without overwriting anything typed in.
            var existing = db.find("select id from module_record where workspace_id = ? and type = 'health_log' and day = ? limit 1", current.workspace(), e.getKey());
            if (existing.isPresent()) {
                updated += db.update("update module_record set data = ?::jsonb || data where id = ?", write(data), existing.get().get("id"));
            } else {
                db.update("insert into module_record(id, workspace_id, type, day, data) values (?,?,'health_log',?,?::jsonb)",
                        UUID.randomUUID(), current.workspace(), e.getKey(), write(data));
                added++;
            }
        }
        return Map.of("added", added, "completed", updated);
    }

    /** Sleep and exercise records only. External entities are disabled. */
    private static void appleHealth(InputStream in, Map<LocalDate, Map<String, Double>> days) {
        XMLInputFactory factory = XMLInputFactory.newFactory();
        factory.setProperty(XMLInputFactory.SUPPORT_DTD, false);
        factory.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, false);
        var stamp = java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss Z");
        try {
            XMLStreamReader xml = factory.createXMLStreamReader(in);
            int records = 0;
            while (xml.hasNext()) {
                if (xml.next() != XMLStreamReader.START_ELEMENT || !xml.getLocalName().equals("Record")) continue;
                if (++records > 3_000_000) throw ApiException.bad("This export is too large");
                String type = xml.getAttributeValue(null, "type"), value = xml.getAttributeValue(null, "value");
                boolean sleep = "HKCategoryTypeIdentifierSleepAnalysis".equals(type) && value != null && value.contains("Asleep");
                boolean exercise = "HKQuantityTypeIdentifierAppleExerciseTime".equals(type);
                if (!sleep && !exercise) continue;
                var start = java.time.OffsetDateTime.parse(xml.getAttributeValue(null, "startDate"), stamp);
                var end = java.time.OffsetDateTime.parse(xml.getAttributeValue(null, "endDate"), stamp);
                // A night's sleep counts towards the day it ends.
                var values = days.computeIfAbsent(end.toLocalDate(), d -> new HashMap<>());
                if (sleep) values.merge("sleepHours", java.time.Duration.between(start, end).getSeconds() / 3600.0, (a, b) -> Math.min(24, a + b));
                else values.merge("activeMin", Double.parseDouble(value), (a, b) -> Math.min(1440, a + b));
            }
        } catch (XMLStreamException | java.time.format.DateTimeParseException | NullPointerException | NumberFormatException e) {
            throw ApiException.bad("This does not look like an Apple Health export");
        }
        days.values().forEach(v -> v.replaceAll((k, n) -> Math.round(n * 10) / 10.0));
    }

    private static List<Map<String, String>> table(MultipartFile file, String... needed) throws IOException {
        var rows = Csv.read(new String(file.getBytes(), StandardCharsets.UTF_8));
        if (rows.isEmpty() || rows.size() > 5001) throw ApiException.bad("Use a header row and at most 5000 lines");
        List<String> head = rows.get(0).stream().map(h -> h.trim().toLowerCase(Locale.ROOT)).toList();
        for (String n : needed) if (!head.contains(n)) throw ApiException.bad("The file needs a '" + n + "' column");
        return rows.stream().skip(1).map(row -> {
            Map<String, String> m = new HashMap<>();
            for (int i = 0; i < head.size() && i < row.size(); i++) m.put(head.get(i), row.get(i).trim());
            return m;
        }).toList();
    }

    private String write(Object o) {
        try {
            return json.writeValueAsString(o);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String hash(String s) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
