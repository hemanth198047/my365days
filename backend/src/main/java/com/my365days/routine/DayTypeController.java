package com.my365days.routine;

import com.my365days.core.*;
import com.my365days.onboarding.RoutineMaker;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

/** Ready-made kinds of day, routines for chosen weekdays or date ranges, and routine files. */
@RestController
@RequestMapping("/api/routines")
public class DayTypeController {
    /** workStart and workEnd are minutes of the day; null means no work or school block. */
    private record Kind(String label, int wake, int bed, Integer workStart, Integer workEnd, int commute, int exercise, int family, boolean student) {}

    private static final Map<String, Kind> KINDS = new LinkedHashMap<>();
    static {
        KINDS.put("OFFICE", new Kind("Office day", 360, 1350, 570, 1110, 45, 30, 60, false));
        KINDS.put("WORK_FROM_HOME", new Kind("Work from home day", 390, 1350, 570, 1080, 0, 45, 75, false));
        KINDS.put("BUSINESS", new Kind("Business day", 360, 1350, 600, 1200, 20, 30, 45, false));
        KINDS.put("SCHOOL", new Kind("School day", 390, 1290, 510, 930, 30, 45, 60, true));
        KINDS.put("EXAM", new Kind("Examination day", 390, 1290, 540, 780, 45, 20, 45, true));
        KINDS.put("HOLIDAY", new Kind("Holiday", 450, 1380, null, null, 0, 45, 180, false));
        KINDS.put("VACATION", new Kind("Vacation day", 480, 1380, null, null, 0, 60, 240, false));
        KINDS.put("TRAVEL", new Kind("Travel day", 360, 1350, 540, 1020, 0, 0, 30, false));
        KINDS.put("RECOVERY", new Kind("Recovery day", 480, 1290, null, null, 0, 20, 60, false));
    }

    public record Preset(@NotBlank String kind) {}
    public record Variant(@NotBlank @Size(max = 80) String name, @NotBlank @Size(max = 80) String variant, @Min(1) @Max(127) int weekdays) {}
    public record Period(@NotNull UUID routineId, @NotNull LocalDate from, @NotNull LocalDate to) {}
    public record FileBlock(int startMin, int endMin, @NotBlank @Size(max = 80) String category, @NotBlank @Size(max = 1000) String activity) {}
    public record FileVariant(@NotBlank @Size(max = 80) String variant, @Min(0) @Max(127) int weekdays, @NotNull @Size(max = 200) List<@Valid FileBlock> blocks) {}
    public record RoutineFile(@NotBlank @Size(max = 80) String name, @NotNull @Size(min = 1, max = 7) List<@Valid FileVariant> variants) {}

    private final Db db;
    private final Current current;
    private final RoutineController routines;

    DayTypeController(Db db, Current current, RoutineController routines) {
        this.db = db;
        this.current = current;
        this.routines = routines;
    }

    @GetMapping("/kinds")
    public List<Map<String, String>> kinds() {
        return KINDS.entrySet().stream().map(e -> Map.of("id", e.getKey(), "label", e.getValue().label())).toList();
    }

    /** Adds an inactive routine for this kind of day, to edit and apply to dates. */
    @PostMapping("/presets")
    @Transactional
    public void preset(@Valid @RequestBody Preset p) {
        Kind k = KINDS.get(p.kind());
        if (k == null) throw ApiException.bad("Unknown kind of day");
        List<FileBlock> blocks = RoutineMaker.day(new RoutineMaker.Shape(k.wake(), k.bed(), k.workStart(), k.workEnd(), k.commute(), k.exercise(), k.family(), k.student()), true)
                .stream().map(b -> new FileBlock(b.startMin(), b.endMin(), b.category(),
                        "TRAVEL".equals(p.kind()) && "Official work".equals(b.category()) ? "Travel, with breaks" : b.activity())).toList();
        add(new RoutineFile(k.label(), List.of(new FileVariant("Every day", 127, blocks))));
    }

    /** Gives chosen weekdays their own variant; other variants of the routine lose those days. */
    @PostMapping("/variants")
    @Transactional
    public void variant(@Valid @RequestBody Variant v) {
        UUID ws = current.workspace();
        var source = db.one("select id, active from routine where workspace_id = ? and name = ? order by weekdays desc limit 1", ws, v.name());
        if (db.find("select 1 from routine where workspace_id = ? and name = ? and variant = ?", ws, v.name(), v.variant().trim()).isPresent())
            throw ApiException.conflict("This routine already has a variant with that name");
        UUID copy = (UUID) db.one("select id from routine where workspace_id = ? and name = ? and (weekdays & ?) <> 0 union all select ? limit 1",
                ws, v.name(), v.weekdays(), source.get("id")).get("id");
        db.update("update routine set weekdays = weekdays & ~(?::int) where workspace_id = ? and name = ?", v.weekdays(), ws, v.name());
        UUID id = UUID.randomUUID();
        db.update("insert into routine(id, workspace_id, name, variant, weekdays, active) values (?,?,?,?,?,?)",
                id, ws, v.name(), v.variant().trim(), v.weekdays(), source.get("active"));
        db.update("insert into routine_block(id, routine_id, start_min, end_min, category, activity) "
                + "select gen_random_uuid(), ?, start_min, end_min, category, activity from routine_block where routine_id = ?", id, copy);
    }

    /** Uses one routine for every date in a range. Days with a saved schedule keep it. */
    @PostMapping("/periods")
    @Transactional
    public Map<String, Integer> period(@Valid @RequestBody Period p) {
        routines.own(p.routineId());
        check(p.from(), p.to());
        UUID ws = current.workspace();
        int applied = db.update("""
                insert into routine_override(workspace_id, day, routine_id)
                select ?, d::date, ? from generate_series(?::date, ?::date, interval '1 day') d
                where not exists (select 1 from planned_day x where x.workspace_id = ? and x.day = d::date)
                on conflict (workspace_id, day) do update set routine_id = excluded.routine_id""",
                ws, p.routineId(), p.from(), p.to(), ws);
        return Map.of("applied", applied, "kept", (int) ChronoUnit.DAYS.between(p.from(), p.to()) + 1 - applied);
    }

    @DeleteMapping("/periods")
    public Map<String, Integer> clear(@RequestParam LocalDate from, @RequestParam LocalDate to) {
        check(from, to);
        return Map.of("cleared", db.update("delete from routine_override where workspace_id = ? and day between ? and ?", current.workspace(), from, to));
    }

    @GetMapping("/periods")
    public List<Map<String, Object>> periods() {
        return db.rows("""
                select min(day) as first, max(day) as last, name, variant, count(*)::int as days from (
                  select o.day, r.name, r.variant, o.day - (row_number() over (partition by o.routine_id order by o.day))::int as grp
                  from routine_override o join routine r on r.id = o.routine_id
                  where o.workspace_id = ? and o.day >= current_date - 7) x
                group by name, variant, grp order by first limit 50""", current.workspace());
    }

    @GetMapping("/file")
    public RoutineFile export(@RequestParam String name) {
        var variants = db.rows("select id, variant, weekdays from routine where workspace_id = ? and name = ? order by variant", current.workspace(), name);
        if (variants.isEmpty()) throw ApiException.notFound("No such routine");
        return new RoutineFile(name, variants.stream().map(v -> new FileVariant((String) v.get("variant"), (Integer) v.get("weekdays"),
                db.rows("select start_min, end_min, category, activity from routine_block where routine_id = ? order by start_min", v.get("id")).stream()
                        .map(b -> new FileBlock((Integer) b.get("startMin"), (Integer) b.get("endMin"), (String) b.get("category"), (String) b.get("activity"))).toList())).toList());
    }

    /** A routine file is checked like anything typed in; a name already in use gets a number. */
    @PostMapping("/file")
    @Transactional
    public Map<String, String> add(@Valid @RequestBody RoutineFile file) {
        UUID ws = current.workspace();
        String base = file.name().trim(), name = base;
        for (int i = 2; db.find("select 1 from routine where workspace_id = ? and name = ?", ws, name).isPresent(); i++) {
            if (i > 50) throw ApiException.conflict("Too many routines with this name");
            name = base + " " + i;
        }
        for (FileVariant v : file.variants()) {
            UUID id = UUID.randomUUID();
            db.update("insert into routine(id, workspace_id, name, variant, weekdays) values (?,?,?,?,?)", id, ws, name, v.variant(), v.weekdays());
            routines.replace(id, v.blocks().stream().map(b -> new RoutineController.Block(b.startMin(), b.endMin(), b.category(), b.activity())).toList());
        }
        return Map.of("name", name);
    }

    private static void check(LocalDate from, LocalDate to) {
        if (to.isBefore(from) || ChronoUnit.DAYS.between(from, to) > 120) throw ApiException.bad("Choose up to four months");
    }
}
