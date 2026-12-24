package com.my365days.account;

import com.my365days.core.*;
import com.my365days.planner.DayService;
import java.time.*;
import java.util.*;
import org.springframework.stereotype.Service;

/** Works out what is due for one account, with quiet hours in the user's time zone. */
@Service
public class Reminders {
    private final Db db;
    private final DayService days;

    Reminders(Db db, DayService days) {
        this.db = db;
        this.days = days;
    }

    public Map<String, Object> due(UUID user, UUID ws) {
        var u = db.one("select timezone, reminders_enabled, quiet_start_min, quiet_end_min, max_reminders_per_day from app_user where id = ?", user);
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
        // Plan expiry is told even when schedule reminders are off: nothing renews by itself.
        db.find("select plan, plan_until::date as until from app_user where id = ? and plan <> 'FREE' and plan_until > now() and plan_until < now() + interval '7 days'", user)
                .ifPresent(r -> add(items, "renew:" + r.get("until"), "Your " + r.get("plan").toString().toLowerCase(Locale.ROOT) + " plan ends on " + r.get("until") + ". Renew under Connect if you want to keep it."));
        var snoozed = db.rows("select reminder_key from reminder_snooze where workspace_id = ? and until > now()", ws)
                .stream().map(r -> r.get("reminderKey")).toList();
        items.removeIf(i -> snoozed.contains(i.get("key")));
        return Map.of("items", items, "quiet", quiet, "maxPerDay", u.get("maxRemindersPerDay"),
                "settings", new ReminderController.Settings((Boolean) u.get("remindersEnabled"), qs, qe, (Integer) u.get("maxRemindersPerDay")));
    }

    private static void add(List<Map<String, String>> items, String key, String text) {
        items.add(Map.of("key", key, "text", text));
    }
}
