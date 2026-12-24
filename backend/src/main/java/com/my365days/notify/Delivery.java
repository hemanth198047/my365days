package com.my365days.notify;

import com.my365days.account.Reminders;
import com.my365days.core.Db;
import java.util.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Sends due reminders by email and push, once each, within quiet hours and the daily limit. Single instance only. */
@Component
public class Delivery {
    private static final Logger LOG = LoggerFactory.getLogger(Delivery.class);

    private final Db db;
    private final Reminders reminders;
    private final Mailer mail;
    private final Push push;
    private final String appUrl;

    Delivery(Db db, Reminders reminders, Mailer mail, Push push, @Value("${app-url}") String appUrl) {
        this.db = db;
        this.reminders = reminders;
        this.mail = mail;
        this.push = push;
        this.appUrl = appUrl;
    }

    @Scheduled(fixedDelayString = "${delivery.interval-ms:60000}", initialDelayString = "${delivery.interval-ms:60000}")
    public void run() {
        if (!mail.configured() && !push.web() && !push.expo()) return;
        db.update("delete from delivery where at < now() - interval '40 days'");
        var people = db.rows("""
                select u.id, w.id as workspace_id, u.email, (u.email_reminders and u.email_verified_at is not null) as by_email
                from app_user u join workspace w on w.owner_id = u.id
                where (u.email_reminders and u.email_verified_at is not null) or exists (select 1 from push_target p where p.user_id = u.id)""");
        for (var p : people) {
            try {
                deliver((UUID) p.get("id"), (UUID) p.get("workspaceId"), (String) p.get("email"), (Boolean) p.get("byEmail"));
            } catch (RuntimeException e) {
                LOG.warn("Reminder delivery failed for one account: {}", e.getClass().getSimpleName());
            }
        }
    }

    @SuppressWarnings("unchecked")
    private void deliver(UUID user, UUID ws, String email, boolean byEmail) {
        var due = reminders.due(user, ws);
        if ((Boolean) due.get("quiet")) return;
        int sentToday = (Integer) db.one("select count(*)::int as n from delivery where user_id = ? and at >= now() - interval '24 hours'", user).get("n");
        int room = (Integer) due.get("maxPerDay") - sentToday;
        List<String> texts = new ArrayList<>();
        for (var item : (List<Map<String, String>>) due.get("items")) {
            if (texts.size() >= room) break;
            if (db.update("insert into delivery(user_id, reminder_key) values (?,?) on conflict do nothing", user, item.get("key")) == 1)
                texts.add(item.get("text"));
        }
        if (texts.isEmpty()) return;
        String body = String.join("\n", texts);
        if (byEmail) mail.send(email, "My365Days reminder", body + "\n\n" + appUrl + "/today\nTurn these off under Settings.");
        for (var t : db.rows("select kind, address from push_target where user_id = ?", user)) {
            String address = (String) t.get("address");
            var result = "WEB".equals(t.get("kind")) ? push.wake(address) : push.mobile(address, body);
            if (result == Push.Result.GONE) db.update("delete from push_target where kind = ? and address = ?", t.get("kind"), address);
        }
    }
}
