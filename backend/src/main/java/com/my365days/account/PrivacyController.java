package com.my365days.account;

import com.my365days.core.*;
import java.util.*;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.web.bind.annotation.*;

/** How long coach conversations are kept, and the record of what was agreed to and when. */
@RestController
@RequestMapping("/api/account")
public class PrivacyController {
    private final Db db;
    private final Current current;

    PrivacyController(Db db, Current current) {
        this.db = db;
        this.current = current;
    }

    @GetMapping("/privacy")
    public Map<String, Object> privacy() {
        UUID ws = current.workspace();
        var row = db.find("select retention_days from ai_settings where workspace_id = ?", ws);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("retentionDays", row.map(r -> r.get("retentionDays")).orElse(null));
        out.put("consents", db.rows("select at, kind, detail from consent_event where workspace_id = ? order by at desc limit 100", ws));
        return out;
    }

    public record Retention(@jakarta.validation.constraints.Min(1) @jakarta.validation.constraints.Max(3650) Integer days) {}

    @PutMapping("/privacy")
    public void retention(@jakarta.validation.Valid @RequestBody Retention r) {
        UUID ws = current.workspace();
        db.update("insert into ai_settings(workspace_id) values (?) on conflict do nothing", ws);
        db.update("update ai_settings set retention_days = ? where workspace_id = ?", r.days(), ws);
        purge();
    }

    @Scheduled(fixedDelayString = "${retention.interval-ms:3600000}", initialDelayString = "${retention.interval-ms:3600000}")
    public void purge() {
        db.update("""
                delete from ai_message m using ai_settings s where s.workspace_id = m.workspace_id and s.retention_days is not null
                  and m.at < now() - make_interval(days => s.retention_days)""");
    }
}
