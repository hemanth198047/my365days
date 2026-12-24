package com.my365days.account;

import com.my365days.core.*;
import com.my365days.family.FamilyService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.util.*;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

/** Full data export and permanent account deletion. */
@RestController
@RequestMapping("/api/account")
public class DataController {
    public record Delete(@NotBlank String password) {}

    private static final List<String> TABLES = List.of("profile", "goal", "task", "routine", "planned_day", "time_block", "daily_plan",
            "daily_track", "financial_entry", "financial_target", "weekly_review", "periodic_review", "focus_session", "focus_step",
            "plan_change", "routine_override", "reminder_snooze",
            "ai_settings", "ai_usage", "ai_message", "ai_memory", "ai_proposal",
            "family_member", "module_record", "external_event", "planning_preference", "block_timer", "score_setting");

    private final Db db;
    private final Current current;
    private final PasswordEncoder passwords;

    private final FamilyService families;
    private final com.my365days.billing.SubscriptionController subscriptions;
    private final com.my365days.modules.JournalSeal journal;
    private final com.fasterxml.jackson.databind.ObjectMapper mapper;

    DataController(Db db, Current current, PasswordEncoder passwords, FamilyService families,
                   com.my365days.modules.JournalSeal journal, com.fasterxml.jackson.databind.ObjectMapper mapper,
                   com.my365days.billing.SubscriptionController subscriptions) {
        this.subscriptions = subscriptions;
        this.journal = journal;
        this.mapper = mapper;
        this.families = families;
        this.db = db;
        this.current = current;
        this.passwords = passwords;
    }

    /** The last 100 security relevant actions on this account. */
    @GetMapping("/activity")
    public List<Map<String, Object>> activity() {
        return db.rows("select at, action, status, ip from audit_event where user_id = ? order by at desc, id desc limit 100", current.user());
    }

    @GetMapping("/export")
    public ResponseEntity<Map<String, Object>> export() {
        UUID ws = current.workspace();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("account", db.one("select email, display_name, timezone, currency, created_at from app_user where id = ?", current.user()));
        // Table names are the constants above. to_jsonb keeps jsonb columns readable.
        for (String t : TABLES) out.put(t, json("select to_jsonb(x)::text as j from " + t + " x where workspace_id = ?", ws));
        // Journal entries are sealed in the database but the owner's export reads normally.
        out.put("module_record", db.rows("select to_jsonb(x)::text as j from module_record x where workspace_id = ?", ws).stream().map(r -> {
            try {
                Map<String, Object> row = mapper.readValue((String) r.get("j"), new com.fasterxml.jackson.core.type.TypeReference<LinkedHashMap<String, Object>>() {});
                if (row.get("data") instanceof Map<?, ?> d) {
                    @SuppressWarnings("unchecked") Map<String, Object> data = (Map<String, Object>) d;
                    journal.open(data);
                }
                return row;
            } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
                throw new IllegalStateException(e);
            }
        }).toList());
        out.put("routine_block", json("select to_jsonb(x)::text as j from routine_block x join routine r on r.id = x.routine_id where r.workspace_id = ?", ws));
        for (String t : List.of("milestone", "goal_dependency", "key_result", "goal_risk", "goal_evidence", "goal_history", "goal_file"))
            out.put(t, json("select to_jsonb(x)::text as j from " + t + " x join goal g on g.id = x.goal_id where g.workspace_id = ?", ws));
        out.put("family_item", json("select to_jsonb(x)::text as j from family_item x join family_member m on m.id = x.created_by where m.workspace_id = ?", ws));
        out.put("routine_template", json("select to_jsonb(x)::text as j from routine_template x join workspace w on w.owner_id = x.owner_id where w.id = ?", ws));
        out.put("task_dependency", json("select to_jsonb(x)::text as j from task_dependency x join task t on t.id = x.task_id where t.workspace_id = ?", ws));
        out.put("consent_event", json("select to_jsonb(x)::text as j from consent_event x where workspace_id = ?", ws));
        out.put("subscription", json("select to_jsonb(x)::text as j from subscription x join workspace w on w.owner_id = x.user_id where w.id = ?", ws));
        out.put("payment", json("select to_jsonb(x)::text as j from payment x join workspace w on w.owner_id = x.user_id where w.id = ?", ws));
        out.put("audit_event", json("select to_jsonb(x)::text as j from audit_event x join workspace w on w.owner_id = x.user_id where w.id = ?", ws));
        return ResponseEntity.ok().header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"my365days-data.json\"").body(out);
    }

    @PostMapping("/delete")
    @Transactional
    public void delete(@Valid @RequestBody Delete d) {
        var user = db.one("select password_hash from app_user where id = ?", current.user());
        if (!passwords.matches(d.password(), (String) user.get("passwordHash"))) throw ApiException.bad("The password is incorrect");
        subscriptions.cancelAll(current.user());
        families.detach(current.workspace());
        db.update("delete from app_user where id = ?", current.user());
    }

    private List<Object> json(String sql, UUID ws) {
        return db.rows(sql, ws).stream().map(r -> (Object) new com.fasterxml.jackson.databind.util.RawValue((String) r.get("j"))).toList();
    }
}
