package com.my365days.account;

import com.my365days.core.*;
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
    private final Reminders reminders;

    ReminderController(Db db, Current current, Reminders reminders) {
        this.db = db;
        this.current = current;
        this.reminders = reminders;
    }

    @GetMapping
    public Map<String, Object> list() {
        return reminders.due(current.user(), current.workspace());
    }

    @PostMapping("/snooze")
    public void snooze(@Valid @RequestBody Snooze s) {
        db.update("""
                insert into reminder_snooze(workspace_id, reminder_key, until) values (?,?,?)
                on conflict (workspace_id, reminder_key) do update set until = excluded.until""",
                current.workspace(), s.key(), Instant.now().plus(Duration.ofMinutes(s.minutes())));
    }

    @GetMapping("/kinds")
    public Map<String, Reminders.Pref> kinds() {
        return reminders.preferences(current.workspace());
    }

    public record Kind(@Pattern(regexp = "blocks|meetings|learning|family|health|morning|evening") @NotNull String kind,
                       boolean enabled, @Min(1) @Max(120) int leadMin) {}

    @PutMapping("/kinds")
    public void kind(@Valid @RequestBody Kind k) {
        db.update("""
                insert into notification_pref(workspace_id, kind, enabled, lead_min) values (?,?,?,?)
                on conflict (workspace_id, kind) do update set enabled = excluded.enabled, lead_min = excluded.lead_min""",
                current.workspace(), k.kind(), k.enabled(), k.leadMin());
    }

    @PutMapping("/settings")
    public void settings(@Valid @RequestBody Settings s) {
        db.update("update app_user set reminders_enabled=?, quiet_start_min=?, quiet_end_min=?, max_reminders_per_day=? where id=?",
                s.enabled(), s.quietStartMin(), s.quietEndMin(), s.maxPerDay(), current.user());
    }
}
