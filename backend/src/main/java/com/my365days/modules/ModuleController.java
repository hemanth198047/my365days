package com.my365days.modules;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.my365days.core.*;
import com.my365days.modules.ModuleTypes.Type;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/modules")
public class ModuleController {
    private final com.my365days.billing.Entitlements entitlements;
    private final Db db;
    private final JournalSeal seal;
    private final Current current;
    private final ObjectMapper json;

    ModuleController(Db db, Current current, ObjectMapper json, com.my365days.billing.Entitlements entitlements,
                     JournalSeal seal) {
        this.seal = seal;
        this.entitlements = entitlements;
        this.db = db;
        this.current = current;
        this.json = json;
    }

    @GetMapping("/types")
    public Collection<Type> types() {
        return ModuleTypes.ALL.values();
    }

    @GetMapping("/records/{type}")
    public List<Map<String, Object>> list(@PathVariable String type) {
        type(type);
        LocalDate today = today();
        return records(type).stream().map(r -> {
            if (ModuleTypes.ALL.get(type).check()) {
                Set<LocalDate> done = done(r);
                r.put("doneToday", done.contains(today));
                r.put("streak", ModuleRules.streak(done, today));
            }
            return r;
        }).toList();
    }

    @PostMapping("/records/{type}")
    public Map<String, Object> add(@PathVariable String type, @RequestBody Map<String, Object> body) {
        Type t = type(type);
        if (t.area().equals("business")) entitlements.requireBusiness(current.workspace());
        var data = ModuleRules.clean(t, body);
        UUID id = UUID.randomUUID();
        db.update("insert into module_record(id, workspace_id, type, parent_id, day, data) values (?,?,?,?,?,?::jsonb)",
                id, current.workspace(), type, parent(t, body), day(t, data), write(type.equals("journal") ? seal.close(data) : data));
        return Map.of("id", id);
    }

    @PutMapping("/records/{type}/{id}")
    @Transactional
    public void change(@PathVariable String type, @PathVariable UUID id, @RequestBody Map<String, Object> body) {
        Type t = type(type);
        var data = ModuleRules.clean(t, body);
        var old = read(one(type, id));
        if (old.containsKey("done")) data.put("done", old.get("done"));
        db.update("update module_record set parent_id=?, day=?, data=?::jsonb where id=? and workspace_id=?",
                parent(t, body), day(t, data), write(type.equals("journal") ? seal.close(data) : data), id, current.workspace());
    }

    @DeleteMapping("/records/{type}/{id}")
    public void delete(@PathVariable String type, @PathVariable UUID id) {
        db.require(db.update("delete from module_record where id=? and type=? and workspace_id=?", id, type, current.workspace()));
    }

    /** Ticks or unticks today for habits and operations checklists. */
    @PostMapping("/records/{type}/{id}/check")
    @Transactional
    public void check(@PathVariable String type, @PathVariable UUID id, @RequestParam boolean done) {
        if (!type(type).check()) throw ApiException.bad("This record cannot be ticked");
        var row = one(type, id);
        var data = read(row);
        Set<String> days = new TreeSet<>();
        if (data.get("done") instanceof List<?> l) l.forEach(x -> days.add(x.toString()));
        if (done) days.add(today().toString());
        else days.remove(today().toString());
        data.put("done", days);
        db.update("update module_record set data=?::jsonb where id=? and workspace_id=?", write(data), id, current.workspace());
    }

    @PostMapping("/records/{type}/{id}/review")
    @Transactional
    public Map<String, Object> review(@PathVariable String type, @PathVariable UUID id, @RequestParam boolean remembered) {
        if (!type.equals("revision") && !type.equals("flashcard")) throw ApiException.bad("This record is not reviewed");
        var data = read(one(type, id));
        int next = ModuleRules.nextInterval(((Number) data.getOrDefault("interval", 1)).intValue(), remembered);
        LocalDate due = today().plusDays(next);
        data.put("interval", next);
        data.put("nextDue", due.toString());
        db.update("update module_record set day=?, data=?::jsonb where id=? and workspace_id=?", due, write(data), id, current.workspace());
        return Map.of("nextDue", due, "interval", next);
    }

    @PostMapping("/records/maintenance/{id}/done")
    @Transactional
    public Map<String, Object> maintained(@PathVariable UUID id) {
        var data = read(one("maintenance", id));
        LocalDate next = today().plusDays(((Number) data.getOrDefault("everyDays", 30)).longValue());
        data.put("nextDue", next.toString());
        data.put("lastDone", today().toString());
        db.update("update module_record set day=?, data=?::jsonb where id=? and workspace_id=?", next, write(data), id, current.workspace());
        return Map.of("nextDue", next);
    }

    /** Every dated record of an area, for one calendar of what is coming. */
    @GetMapping("/calendar/{area}")
    public List<Map<String, Object>> calendar(@PathVariable String area) {
        var types = ModuleTypes.ALL.values().stream().filter(t -> t.area().equals(area) && t.dayField() != null).map(Type::id).toList();
        if (types.isEmpty()) return List.of();
        String marks = String.join(",", Collections.nCopies(types.size(), "?"));
        List<Object> args = new ArrayList<>();
        args.add(current.workspace());
        args.add(today());
        args.addAll(types);
        return db.rows("select day, type, data->>'name' as name from module_record where workspace_id = ? and day >= ? and type in (" + marks + ") order by day limit 30",
                args.toArray()).stream().map(r -> {
            r.put("type", ModuleTypes.ALL.get((String) r.get("type")).label());
            return r;
        }).toList();
    }

    /** Figures worked out from the records; each one is empty until there is something to count. */
    @GetMapping("/insights/{area}")
    public List<String> insights(@PathVariable String area) {
        LocalDate today = today();
        List<String> out = new ArrayList<>();
        UUID ws = current.workspace();
        switch (area) {
            case "student" -> {
                db.rows("select day, data->>'name' as name from module_record where workspace_id=? and type='exam' and day>=? order by day limit 3", ws, today)
                        .forEach(e -> out.add(e.get("name") + ": " + (((LocalDate) e.get("day")).toEpochDay() - today.toEpochDay()) + " days left"));
                count(out, "homework overdue", "type='homework' and data->>'state'='Open' and day < ?", today);
                count(out, "topics due for revision", "type='revision' and day <= ?", today);
                count(out, "flashcards to test yourself on", "type='flashcard' and day <= ?", today);
                var studied = db.one("select coalesce(sum((data->>'minutes')::numeric),0) as m from module_record where workspace_id=? and type='study_session' and day > ?", ws, today.minusDays(7));
                if (((Number) studied.get("m")).intValue() > 0)
                    out.add("Studied in the last 7 days: " + Math.round(((Number) studied.get("m")).doubleValue() / 6) / 10.0 + " hours");
                db.rows("""
                        select s.data->>'name' as name, round(avg((m.data->>'score')::numeric * 100 / (m.data->>'outOf')::numeric), 1) as average,
                               (s.data->>'targetMark')::numeric as target
                        from module_record m join module_record s on s.id = m.parent_id and s.workspace_id = m.workspace_id
                        where m.workspace_id=? and m.type='mark' group by s.id order by average""", ws)
                        .forEach(r -> {
                            double avg = ((Number) r.get("average")).doubleValue();
                            double target = r.get("target") == null ? 60 : ((Number) r.get("target")).doubleValue();
                            out.add(r.get("name") + ": average " + r.get("average") + "%" + (avg < target ? " (below target, needs work)" : ""));
                        });
            }
            case "work" -> {
                count(out, "open work items past their date", "type='work_item' and data->>'state'<>'Done' and day < ?", today);
                count(out, "achievements recorded this year", "type='achievement' and day >= ?", today.withDayOfYear(1));
            }
            case "business" -> {
                var mrr = db.one("""
                        select coalesce(sum((data->>'monthlyFee')::numeric),0) as mrr, count(*)::int as n from module_record
                        where workspace_id=? and type='customer' and day <= ? and (data->>'ended' is null or (data->>'ended')::date > ?)""", ws, today, today);
                if ((Integer) mrr.get("n") > 0) {
                    java.math.BigDecimal m = (java.math.BigDecimal) mrr.get("mrr");
                    out.add("Monthly recurring revenue (run rate, not recorded income): " + m.stripTrailingZeros().toPlainString());
                    out.add("Annual run rate: " + m.multiply(java.math.BigDecimal.valueOf(12)).stripTrailingZeros().toPlainString());
                    out.add("Paying customers: " + mrr.get("n"));
                }
                var leads = db.one("""
                        select count(*) filter (where data->>'stage'='Won')::int as won,
                               count(*) filter (where data->>'stage' in ('Won','Lost'))::int as closed
                        from module_record where workspace_id=? and type='lead'""", ws);
                if ((Integer) leads.get("closed") > 0)
                    out.add("Lead conversion: " + Math.round(100.0 * (Integer) leads.get("won") / (Integer) leads.get("closed")) + "% of closed leads");
                db.rows("""
                        select data->>'name' as name, (data->>'pain')::numeric * (data->>'reach')::numeric / (data->>'effort')::numeric as score
                        from module_record where workspace_id=? and type='idea' and data->>'pain' is not null and data->>'reach' is not null
                          and data->>'effort' is not null order by score desc limit 3""", ws)
                        .forEach(r -> out.add("Idea score (pain × reach ÷ effort) " + Math.round(((Number) r.get("score")).doubleValue() * 10) / 10.0 + ": " + r.get("name")));
                long building = db.rows("select 1 from module_record where workspace_id=? and type='product' and data->>'stage' in ('Building','Beta')", ws).size();
                count(out, "maintenance or cleaning jobs due", "type='maintenance' and day <= ?", today);
                db.rows("""
                        select data->>'name' as name, data->>'quantity' as q from module_record where workspace_id=? and type='stock'
                        and (data->>'quantity')::numeric <= (data->>'reorderAt')::numeric limit 10""", ws)
                        .forEach(r -> out.add("Reorder " + r.get("name") + " (" + new java.math.BigDecimal((String) r.get("q")).stripTrailingZeros().toPlainString() + " left)"));
                var kept = db.one("""
                        select count(*)::int as ever, count(*) filter (where data->>'ended' is null or (data->>'ended')::date > ?)::int as still
                        from module_record where workspace_id=? and type='customer'""", today, ws);
                if ((Integer) kept.get("ever") >= 3)
                    out.add("Customers still with you: " + Math.round(100.0 * (Integer) kept.get("still") / (Integer) kept.get("ever")) + "% of " + kept.get("ever"));
                if (building > 1) out.add(building + " products are in progress. Consider finishing one before starting another.");
            }
            case "learning" -> {
                var t = db.one("select coalesce(sum((data->>'minutes')::numeric),0) as m from module_record where workspace_id=? and type='study_log' and day > ?", ws, today.minusDays(7));
                double minutes = ((Number) t.get("m")).doubleValue();
                var planned = db.one("""
                        select coalesce(sum(end_min - start_min), 0)::int as m from time_block
                        where workspace_id=? and day > ? and day <= ? and lower(category) ~ 'learn|study'""", ws, today.minusDays(7), today);
                if (minutes > 0 || (Integer) planned.get("m") > 0)
                    out.add("Learning in the last 7 days: " + Math.round(minutes / 6) / 10.0 + " hours logged, "
                            + Math.round((Integer) planned.get("m") / 6.0) / 10.0 + " hours planned on saved days");
            }
            case "wellness" -> {
                var a = db.one("""
                        select round(avg((data->>'sleepHours')::numeric),1) as sleep, round(avg((data->>'activeMin')::numeric)) as active,
                               round(avg((data->>'mood')::numeric),1) as mood
                        from module_record where workspace_id=? and type='health_log' and day > ?""", ws, today.minusDays(7));
                if (a.get("sleep") != null) out.add("Average sleep, last 7 days: " + a.get("sleep") + " hours");
                if (a.get("active") != null) out.add("Average active minutes: " + a.get("active"));
                if (a.get("mood") != null) out.add("Average mood: " + a.get("mood") + " of 5");
            }
            default -> throw ApiException.notFound("Unknown area");
        }
        return out;
    }

    private void count(List<String> out, String label, String where, LocalDate param) {
        int n = (Integer) db.one("select count(*)::int as n from module_record where workspace_id=? and " + where, current.workspace(), param).get("n");
        if (n > 0) out.add(n + " " + label);
    }

    private Type type(String id) {
        Type t = ModuleTypes.ALL.get(id);
        if (t == null) throw ApiException.notFound("Unknown record type");
        return t;
    }

    private LocalDate today() {
        return LocalDate.now(ZoneId.of((String) db.one("select timezone from app_user where id = ?", current.user()).get("timezone")));
    }

    private List<Map<String, Object>> records(String type) {
        return db.rows("select id, parent_id, day, data::text as data from module_record where workspace_id=? and type=? order by day nulls last, created_at limit 500",
                current.workspace(), type).stream().map(r -> {
            Map<String, Object> out = new LinkedHashMap<>(read(r));
            out.put("id", r.get("id"));
            out.put("parent", r.get("parentId"));
            return out;
        }).toList();
    }

    private Map<String, Object> one(String type, UUID id) {
        return db.one("select data::text as data from module_record where id=? and type=? and workspace_id=? for update", id, type, current.workspace());
    }

    private UUID parent(Type t, Map<String, Object> body) {
        var field = t.fields().stream().filter(f -> f.kind() == ModuleTypes.Kind.REF).findFirst();
        Object v = body.get("parent");
        if (field.isEmpty() || v == null || v.toString().isBlank()) return null;
        UUID id;
        try {
            id = UUID.fromString(v.toString());
        } catch (IllegalArgumentException e) {
            throw ApiException.bad("Unknown reference");
        }
        db.one("select 1 from module_record where id=? and type=? and workspace_id=?", id, field.get().options().get(0), current.workspace());
        return id;
    }

    private static LocalDate day(Type t, Map<String, Object> data) {
        Object v = t.dayField() == null ? null : data.get(t.dayField());
        return v == null ? null : LocalDate.parse(v.toString());
    }

    private static Set<LocalDate> done(Map<String, Object> record) {
        Set<LocalDate> out = new HashSet<>();
        if (record.get("done") instanceof List<?> l) l.forEach(x -> out.add(LocalDate.parse(x.toString())));
        return out;
    }

    private Map<String, Object> read(Map<String, Object> row) {
        try {
            Map<String, Object> data = json.readValue((String) row.get("data"), new TypeReference<LinkedHashMap<String, Object>>() {});
            seal.open(data);
            return data;
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    private String write(Map<String, Object> data) {
        try {
            return json.writeValueAsString(data);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }
}
