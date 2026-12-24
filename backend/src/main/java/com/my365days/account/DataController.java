package com.my365days.account;

import com.my365days.core.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.util.*;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

/** Full data export and permanent account deletion. */
@RestController
@RequestMapping("/api/account")
public class DataController {
    public record Delete(@NotBlank String password) {}

    private static final List<String> TABLES = List.of("profile", "goal", "task", "routine", "planned_day", "time_block", "daily_plan",
            "daily_track", "financial_entry", "financial_target", "weekly_review", "periodic_review", "focus_session", "focus_step",
            "plan_change", "routine_override", "reminder_snooze",
            "ai_settings", "ai_usage", "ai_message", "ai_memory", "ai_proposal");

    private final Db db;
    private final Current current;
    private final PasswordEncoder passwords;

    DataController(Db db, Current current, PasswordEncoder passwords) {
        this.db = db;
        this.current = current;
        this.passwords = passwords;
    }

    @GetMapping("/export")
    public ResponseEntity<Map<String, Object>> export() {
        UUID ws = current.workspace();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("account", db.one("select email, display_name, timezone, currency, created_at from app_user where id = ?", current.user()));
        // Table names are the constants above. to_jsonb keeps jsonb columns readable.
        for (String t : TABLES) out.put(t, json("select to_jsonb(x)::text as j from " + t + " x where workspace_id = ?", ws));
        out.put("routine_block", json("select to_jsonb(x)::text as j from routine_block x join routine r on r.id = x.routine_id where r.workspace_id = ?", ws));
        for (String t : List.of("milestone", "goal_dependency"))
            out.put(t, json("select to_jsonb(x)::text as j from " + t + " x join goal g on g.id = x.goal_id where g.workspace_id = ?", ws));
        return ResponseEntity.ok().header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"my365days-data.json\"").body(out);
    }

    @PostMapping("/delete")
    public void delete(@Valid @RequestBody Delete d) {
        var user = db.one("select password_hash from app_user where id = ?", current.user());
        if (!passwords.matches(d.password(), (String) user.get("passwordHash"))) throw ApiException.bad("The password is incorrect");
        db.update("delete from app_user where id = ?", current.user());
    }

    private List<Object> json(String sql, UUID ws) {
        return db.rows(sql, ws).stream().map(r -> (Object) new com.fasterxml.jackson.databind.util.RawValue((String) r.get("j"))).toList();
    }
}
