package com.my365days.planner;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.my365days.core.*;
import com.my365days.planner.ScheduleBuilder.Block;
import com.my365days.planner.ScheduleBuilder.Day;
import com.my365days.planner.ScheduleBuilder.Prefs;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.*;
import java.util.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

/**
 * Proposes daily blocks for open tasks. Nothing changes until the proposal is approved; it is kept as a plan change, so it
 * is approved, rejected and undone the same way as a replan.
 */
@RestController
@RequestMapping("/api/planner")
public class PlannerController {
    public record Preferences(@Min(0) @Max(1439) int dayStart, @Min(1) @Max(1440) int dayEnd, @Min(15) @Max(720) int maxMinutes,
                              @Min(15) @Max(180) int sessionMinutes, @Min(0) @Max(60) int breakMinutes,
                              @Min(0) @Max(127) int restDays, @NotBlank @Pattern(regexp = "MORNING|AFTERNOON|EVENING") String peak) {}
    public record Build(LocalDate from, @Min(1) @Max(28) int days, UUID goalId) {}

    private final Db db;
    private final Current current;
    private final DayService days;
    private final ObjectMapper json;

    PlannerController(Db db, Current current, DayService days, ObjectMapper json) {
        this.db = db;
        this.current = current;
        this.days = days;
        this.json = json;
    }

    @GetMapping("/preferences")
    public Prefs preferences() {
        return prefs(current.workspace());
    }

    @PutMapping("/preferences")
    public void save(@Valid @RequestBody Preferences p) {
        if (p.dayEnd() <= p.dayStart()) throw ApiException.bad("The planning day must end after it starts");
        db.update("""
                insert into planning_preference(workspace_id, day_start, day_end, max_minutes, session_minutes, break_minutes, rest_days, peak)
                values (?,?,?,?,?,?,?,?)
                on conflict (workspace_id) do update set day_start=excluded.day_start, day_end=excluded.day_end, max_minutes=excluded.max_minutes,
                  session_minutes=excluded.session_minutes, break_minutes=excluded.break_minutes, rest_days=excluded.rest_days, peak=excluded.peak""",
                current.workspace(), p.dayStart(), p.dayEnd(), p.maxMinutes(), p.sessionMinutes(), p.breakMinutes(), p.restDays(), p.peak());
    }

    public Prefs prefs(UUID ws) {
        return db.find("select * from planning_preference where workspace_id = ?", ws).map(r -> new Prefs((Integer) r.get("dayStart"),
                (Integer) r.get("dayEnd"), (Integer) r.get("maxMinutes"), (Integer) r.get("sessionMinutes"), (Integer) r.get("breakMinutes"),
                (Integer) r.get("restDays"), (String) r.get("peak"))).orElse(Prefs.DEFAULT);
    }

    /** Free planning minutes in the seven days from the given date. */
    public int weeklyCapacity(UUID ws, LocalDate from) {
        return ScheduleBuilder.capacity(load(ws, from, 7, zone()), prefs(ws));
    }

    @PostMapping("/build")
    @Transactional
    public Map<String, Object> build(@Valid @RequestBody Build b) {
        UUID ws = current.workspace();
        ZoneId zone = zone();
        LocalDateTime now = LocalDateTime.now(zone);
        LocalDate from = b.from() == null || b.from().isBefore(now.toLocalDate()) ? now.toLocalDate() : b.from();
        // Today starts at the next quarter hour.
        int firstMinute = from.equals(now.toLocalDate()) ? Math.min(1440, ((now.getHour() * 60 + now.getMinute()) / 15 + 1) * 15) : 0;
        var input = load(ws, from, b.days(), zone);
        var result = ScheduleBuilder.build(input, tasks(ws, now.toLocalDate(), b.goalId()), prefs(ws), firstMinute);

        var before = new LinkedHashMap<String, List<Block>>();
        var after = new LinkedHashMap<String, List<Block>>();
        for (Day d : input) {
            if (!result.changed().containsKey(d.date())) continue;
            before.put(d.date().toString(), d.blocks());
            after.put(d.date().toString(), result.changed().get(d.date()));
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("explanation", result.explanation());
        out.put("placedMinutes", result.placedMinutes());
        out.put("unplacedMinutes", result.unplacedMinutes());
        out.put("before", before);
        out.put("after", after);
        if (!after.isEmpty()) {
            UUID id = UUID.randomUUID();
            db.update("insert into plan_change(id, workspace_id, title, explanation, before_state, after_state) values (?,?,?,?,?::jsonb,?::jsonb)",
                    id, ws, "Schedule from " + from + " for " + b.days() + " days", String.join("\n", result.explanation()), write(before), write(after));
            out.put("id", id);
        }
        return out;
    }

    private ZoneId zone() {
        return ZoneId.of((String) db.one("select timezone from app_user where id = ?", current.user()).get("timezone"));
    }

    private List<Day> load(UUID ws, LocalDate from, int count, ZoneId zone) {
        List<Day> out = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            LocalDate date = from.plusDays(i);
            List<int[]> busy = new ArrayList<>();
            for (var m : days.blocks(ws, date.minusDays(1)))
                if ((Integer) m.get("endMin") > 1440) busy.add(new int[]{0, (Integer) m.get("endMin") - 1440});
            Instant start = date.atStartOfDay(zone).toInstant(), end = date.plusDays(1).atStartOfDay(zone).toInstant();
            for (var e : db.rows("select starts_at, ends_at from external_event where workspace_id = ? and starts_at < ? and ends_at > ?", ws, end, start)) {
                Instant s = (Instant) e.get("startsAt"), f = (Instant) e.get("endsAt");
                LocalTime a = s.isBefore(start) ? LocalTime.MIN : s.atZone(zone).toLocalTime();
                int to = f.isBefore(end) ? f.atZone(zone).toLocalTime().toSecondOfDay() / 60 : 1440;
                busy.add(new int[]{a.toSecondOfDay() / 60, to});
            }
            // Family events for me or for everyone, and classes on the timetable, are times that are already taken.
            for (var f : db.rows("""
                    select i.start_min, coalesce(i.end_min, i.start_min + 60) as end_min from family_item i
                    join family_member m on m.family_id = i.family_id and m.workspace_id = ?
                    where i.kind in ('EVENT','MEETING','ACTIVITY') and i.day = ? and i.start_min is not null and (i.assignee is null or i.assignee = m.id)""", ws, date))
                busy.add(new int[]{(Integer) f.get("startMin"), Math.min(1440, (Integer) f.get("endMin"))});
            for (var c : db.rows("select data->>'start' as s, data->>'end' as e from module_record where workspace_id = ? and type = 'class_slot' and data->>'weekday' = ?",
                    ws, date.getDayOfWeek().getDisplayName(java.time.format.TextStyle.SHORT, Locale.ENGLISH))) {
                int s = LocalTime.parse((String) c.get("s")).toSecondOfDay() / 60;
                busy.add(new int[]{s, c.get("e") == null ? s + 45 : LocalTime.parse((String) c.get("e")).toSecondOfDay() / 60});
            }
            var blocks = days.blocks(ws, date).stream().map(m -> new Block((UUID) m.get("id"), (Integer) m.get("startMin"), (Integer) m.get("endMin"),
                    (String) m.get("category"), (String) m.get("activity"), (String) m.get("status"), (String) m.get("actualNote"),
                    (Integer) m.get("actualMin"), Boolean.TRUE.equals(m.get("locked")),
                    "PREVIEW".equals(m.get("source")) ? "ROUTINE" : (String) m.get("source"), (UUID) m.get("taskId"))).toList();
            out.add(new Day(date, blocks, busy));
        }
        return out;
    }

    /**
     * Open tasks with the time they still need: the estimate (30 minutes when none) less what is already scheduled ahead or
     * recorded as done. Delegated tasks are someone else's.
     */
    private List<ScheduleBuilder.Task> tasks(UUID ws, LocalDate today, UUID goalId) {
        return db.rows("""
                select t.id, t.title, coalesce(t.category, g.category) as category, t.priority, t.due_date, t.preferred_time,
                  -- A task also cannot start before the day after its prerequisites are scheduled to end.
                  greatest(t.start_date, (select max(b.day) + 1 from task_dependency x join task p on p.id = x.depends_on_id
                      join time_block b on b.task_id = p.id where x.task_id = t.id and p.status in ('TODO','IN_PROGRESS') and b.day >= ?)) as start_date,
                  (select string_agg(x.depends_on_id::text, ',') from task_dependency x join task p on p.id = x.depends_on_id
                    where x.task_id = t.id and p.status in ('TODO','IN_PROGRESS','DELEGATED')) as after,
                  coalesce(t.estimate_min, 30) - coalesce((select sum(case
                      when b.status in ('COMPLETE','PARTIAL') then coalesce(b.actual_min, b.end_min - b.start_min)
                      when b.status is null and b.day >= ? then b.end_min - b.start_min else 0 end)
                    from time_block b where b.task_id = t.id), 0) as minutes,
                  (select d.title from goal_dependency x join goal d on d.id = x.depends_on_id
                    where x.goal_id = t.goal_id and d.status <> 'ACHIEVED' limit 1) as waiting_on
                from task t left join goal g on g.id = t.goal_id
                where t.workspace_id = ? and t.status in ('TODO','IN_PROGRESS') and coalesce(t.delegated_to, '') = ''
                  and (?::uuid is null or t.goal_id = ?::uuid)
                order by t.priority, t.due_date nulls last limit 200""", today, today, ws, goalId, goalId).stream()
                .filter(r -> ((Number) r.get("minutes")).intValue() > 0)
                .map(r -> new ScheduleBuilder.Task((UUID) r.get("id"), (String) r.get("title"), (String) r.get("category"),
                        (Integer) r.get("priority"), (LocalDate) r.get("startDate"), (LocalDate) r.get("dueDate"),
                        ((Number) r.get("minutes")).intValue(), (String) r.get("waitingOn"), (String) r.get("preferredTime"),
                        r.get("after") == null ? List.of() : Arrays.stream(((String) r.get("after")).split(",")).map(UUID::fromString).toList())).toList();
    }

    private String write(Object o) {
        try {
            return json.writeValueAsString(o);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }
}
