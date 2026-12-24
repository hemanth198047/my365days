package com.my365days.account;

import com.my365days.core.*;
import com.my365days.planner.DayService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.*;
import java.util.*;
import org.springframework.web.bind.annotation.*;

/** In-app reminders, computed on request. Quiet hours are applied here, in the user's time zone. */
@RestController
@RequestMapping("/api/reminders")
public class ReminderController {
    public record Settings(boolean enabled, @Min(0) @Max(1439) int quietStartMin, @Min(0) @Max(1439) int quietEndMin,
                           @Min(0) @Max(50) int maxPerDay) {}
    public record Snooze(@NotBlank @Size(max = 200) String key, @Min(5) @Max(10080) int minutes) {}

    private final Db db;
    private final Current current;
    private final DayService days;

    ReminderController(Db db, Current current, DayService days) {
        this.db = db;
        this.current = current;
        this.days = days;
    }

    @GetMapping
    public Map<String, Object> list() {
        UUID ws = current.workspace();
        var u = db.one("select timezone, reminders_enabled, quiet_start_min, quiet_end_min, max_reminders_per_day from app_user where id = ?", current.user());
        ZonedDateTime now = ZonedDateTime.now(ZoneId.of((String) u.get("timezone")));
        LocalDate today = now.toLocalDate();
        int min = now.getHour() * 60 + now.getMinute();
        int qs = (Integer) u.get("quietStartMin"), qe = (Integer) u.get("quietEndMin");
        boolean quiet = qs <= qe ? min >= qs && min < qe : min >= qs || min < qe;
        List<Map<String, String>> items = new ArrayList<>();
        if ((Boolean) u.get("remindersEnabled")) {
            for (var b : days.blocks(ws, today)) {
                int in = (Integer) b.get("startMin") - min;
                if (in > 0 && in <= 15 && !((String) b.get("category")).startsWith("Sleep"))
                    add(items, "block:" + today + ":" + b.get("startMin"), "Starting in " + in + " min: " + b.get("activity"));
            }
            int due = (Integer) db.one("select count(*)::int as n from task where workspace_id = ? and status in ('TODO','IN_PROGRESS') and due_date <= ?", ws, today).get("n");
            if (due > 0) add(items, "tasks:" + today, due + " tasks are due or overdue");
            db.rows("""
                    select m.id, m.title, m.due_date from milestone m join goal g on g.id = m.goal_id
                    where g.workspace_id = ? and not m.done and m.due_date <= ? order by m.due_date limit 5""", ws, today.plusDays(7))
                    .forEach(m -> add(items, "milestone:" + m.get("id"), "Milestone due " + m.get("dueDate") + ": " + m.get("title")));
            if (min < 720 && db.find("select 1 from daily_plan where workspace_id = ? and day = ? and primary_priority is not null", ws, today).isEmpty())
                add(items, "morning:" + today, "Choose today's priority");
            if (today.getDayOfWeek() == DayOfWeek.SUNDAY && db.find("select 1 from weekly_review where workspace_id = ? and week_start = ? and happened is not null",
                    ws, today.minusDays(6)).isEmpty())
                add(items, "weekly:" + today, "Your weekly review is due");
        }
        var snoozed = db.rows("select reminder_key from reminder_snooze where workspace_id = ? and until > now()", ws)
                .stream().map(r -> r.get("reminderKey")).toList();
        items.removeIf(i -> snoozed.contains(i.get("key")));
        return Map.of("items", items, "quiet", quiet, "maxPerDay", u.get("maxRemindersPerDay"),
                "settings", new Settings((Boolean) u.get("remindersEnabled"), qs, qe, (Integer) u.get("maxRemindersPerDay")));
    }

    @PostMapping("/snooze")
    public void snooze(@Valid @RequestBody Snooze s) {
        db.update("""
                insert into reminder_snooze(workspace_id, reminder_key, until) values (?,?,?)
                on conflict (workspace_id, reminder_key) do update set until = excluded.until""",
                current.workspace(), s.key(), Instant.now().plus(Duration.ofMinutes(s.minutes())));
    }

    @PutMapping("/settings")
    public void settings(@Valid @RequestBody Settings s) {
        db.update("update app_user set reminders_enabled=?, quiet_start_min=?, quiet_end_min=?, max_reminders_per_day=? where id=?",
                s.enabled(), s.quietStartMin(), s.quietEndMin(), s.maxPerDay(), current.user());
    }

    private static void add(List<Map<String, String>> items, String key, String text) {
        items.add(Map.of("key", key, "text", text));
    }
}
