package com.my365days.connect;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.my365days.account.DataController;
import com.my365days.connect.Providers.Id;
import com.my365days.core.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/connections")
public class ConnectionController {
    public record Finish(@NotBlank @Size(max = 2000) String code, @NotBlank @Size(max = 100) String state) {}

    private final Db db;
    private final Current current;
    private final Providers providers;
    private final Vault vault;
    private final DataController data;
    private final ObjectMapper json;
    private final String appUrl;
    private final com.my365days.planner.DayService days;

    ConnectionController(Db db, Current current, Providers providers, Vault vault, DataController data, ObjectMapper json, @Value("${app-url}") String appUrl,
                         com.my365days.planner.DayService days) {
        this.days = days;
        this.db = db;
        this.current = current;
        this.providers = providers;
        this.vault = vault;
        this.data = data;
        this.json = json;
        this.appUrl = appUrl.replaceAll("/+$", "");
    }

    @GetMapping
    public List<Map<String, Object>> list() {
        var rows = db.rows("select provider, last_import_at from connection where workspace_id = ?", current.workspace());
        return Arrays.stream(Id.values()).map(p -> {
            var row = rows.stream().filter(r -> r.get("provider").equals(p.name())).findFirst();
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("id", p);
            out.put("available", vault.ready() && providers.configured(p));
            out.put("connected", row.isPresent());
            out.put("lastImportAt", row.map(r -> r.get("lastImportAt")).orElse(null));
            return out;
        }).toList();
    }

    @PostMapping("/{provider}/start")
    public Map<String, String> start(@PathVariable Id provider) {
        ready(provider);
        String state = Tokens.random();
        db.update("delete from oauth_state where expires_at < now()");
        db.update("insert into oauth_state(state_hash, user_id, provider, expires_at) values (?,?,?,?)",
                Tokens.hash(state), current.user(), provider, Instant.now().plus(10, ChronoUnit.MINUTES));
        return Map.of("url", providers.authorizeUrl(provider, redirect(provider), state));
    }

    /**
     * Called by the signed-in web app after the service redirects back. The state must belong to this user, so nobody
     * can get their account attached to someone else's sign-in.
     */
    @PostMapping("/{provider}/finish")
    public void finish(@PathVariable Id provider, @Valid @RequestBody Finish f) {
        ready(provider);
        if (db.update("delete from oauth_state where state_hash = ? and user_id = ? and provider = ? and expires_at > now()",
                Tokens.hash(f.state()), current.user(), provider) == 0)
            throw ApiException.bad("This connection attempt has expired. Start again.");
        save(current.workspace(), provider, providers.exchange(provider, f.code(), redirect(provider)));
    }

    @DeleteMapping("/{provider}")
    @Transactional
    public void disconnect(@PathVariable Id provider) {
        UUID ws = current.workspace();
        db.update("delete from connection where workspace_id = ? and provider = ?", ws, provider);
        db.update("delete from external_event where workspace_id = ? and uid like ?", ws, provider.name() + ":%");
    }

    /** Events for the next 90 days are replaced; tasks are added once and never overwritten. */
    @PostMapping("/{provider}/import")
    @Transactional
    public Map<String, Integer> pull(@PathVariable Id provider) {
        UUID ws = current.workspace();
        String token = access(ws, provider);
        ZoneId zone = ZoneId.of((String) db.one("select timezone from app_user where id = ?", current.user()).get("timezone"));
        Instant from = LocalDate.now(zone).atStartOfDay(zone).toInstant(), to = from.plus(90, ChronoUnit.DAYS);
        var events = providers.events(provider, token, from, to, zone);
        if (provider == Id.GOOGLE || provider == Id.MICROSOFT)
            db.update("delete from external_event where workspace_id = ? and uid like ? and starts_at >= ? and starts_at < ?", ws, provider.name() + ":%", from, to);
        var ours = new HashSet<Object>();
        db.rows("select external_id from pushed_event where workspace_id = ? and provider = ?", ws, provider).forEach(r -> ours.add(r.get("externalId")));
        events.removeIf(e -> ours.contains(e.id()));
        for (var e : events)
            db.update("""
                    insert into external_event(workspace_id, uid, title, starts_at, ends_at) values (?,?,?,?,?)
                    on conflict (workspace_id, uid) do update set title=excluded.title, starts_at=excluded.starts_at, ends_at=excluded.ends_at""",
                    ws, cut(provider.name() + ":" + e.id(), 500), cut(e.title(), 300), e.start(), e.end());
        int added = 0;
        for (var t : providers.todos(provider, token)) {
            if (db.update("insert into external_task(workspace_id, source_id) values (?,?) on conflict do nothing", ws, cut(provider.name() + ":" + t.id(), 500)) == 0) continue;
            db.update("insert into task(id, workspace_id, title, due_date, priority) values (?,?,?,?,3)", UUID.randomUUID(), ws, cut(t.title(), 200), t.due());
            added++;
        }
        db.update("update connection set last_import_at = now() where workspace_id = ? and provider = ?", ws, provider);
        return Map.of("events", events.size(), "tasks", added);
    }

    /**
     * Puts the next seven days of the plan into the user's own calendar, leaving out sleep. What this app added before for those days
     * is removed first; nothing else in the calendar is touched. Not transactional on purpose: each event is remembered as it is made.
     */
    @PostMapping("/{provider}/push")
    public Map<String, Integer> push(@PathVariable Id provider) {
        if (provider != Id.GOOGLE && provider != Id.MICROSOFT) throw ApiException.bad("That service has no calendar here");
        UUID ws = current.workspace();
        String token = access(ws, provider);
        ZoneId zone = ZoneId.of((String) db.one("select timezone from app_user where id = ?", current.user()).get("timezone"));
        LocalDate today = LocalDate.now(zone);
        for (var old : db.rows("select external_id from pushed_event where workspace_id = ? and provider = ? and day >= ?", ws, provider, today)) {
            providers.deleteEvent(provider, token, (String) old.get("externalId"));
            db.update("delete from pushed_event where workspace_id = ? and provider = ? and external_id = ?", ws, provider, old.get("externalId"));
        }
        int added = 0;
        for (LocalDate day = today; day.isBefore(today.plusDays(7)); day = day.plusDays(1)) {
            for (var b : days.blocks(ws, day)) {
                if (((String) b.get("category")).toLowerCase(Locale.ROOT).startsWith("sleep")) continue;
                var start = day.atStartOfDay(zone).plusMinutes((Integer) b.get("startMin")).toInstant();
                var end = day.atStartOfDay(zone).plusMinutes((Integer) b.get("endMin")).toInstant();
                String id = providers.createEvent(provider, token, cut((String) b.get("activity"), 200), start, end);
                db.update("insert into pushed_event(workspace_id, provider, external_id, day) values (?,?,?,?) on conflict do nothing", ws, provider, id, day);
                // Our own events must not come back as busy time on the next import.
                db.update("delete from external_event where workspace_id = ? and uid = ?", ws, cut(provider.name() + ":" + id, 500));
                added++;
            }
        }
        return Map.of("added", added);
    }

    @PostMapping("/{provider}/backup")
    public void backup(@PathVariable Id provider) throws JsonProcessingException {
        UUID ws = current.workspace();
        providers.backup(provider, access(ws, provider), "my365days-" + LocalDate.now() + ".json", json.writeValueAsBytes(data.export().getBody()));
    }

    private void ready(Id p) {
        if (!vault.ready() || !providers.configured(p)) throw ApiException.bad("That connection is not set up on this server");
    }

    private String access(UUID ws, Id p) {
        ready(p);
        var row = db.find("select access_token, refresh_token, expires_at from connection where workspace_id = ? and provider = ?", ws, p)
                .orElseThrow(() -> ApiException.bad("Connect the service first"));
        Instant expires = (Instant) row.get("expiresAt");
        if (expires == null || expires.isAfter(Instant.now())) return vault.open((String) row.get("accessToken"));
        if (row.get("refreshToken") == null) throw ApiException.bad("The connection has expired. Connect again.");
        var t = providers.refresh(p, vault.open((String) row.get("refreshToken")));
        save(ws, p, t);
        return t.access();
    }

    private void save(UUID ws, Id p, Providers.Token t) {
        db.update("""
                insert into connection(workspace_id, provider, access_token, refresh_token, expires_at) values (?,?,?,?,?)
                on conflict (workspace_id, provider) do update set access_token=excluded.access_token,
                  refresh_token=coalesce(excluded.refresh_token, connection.refresh_token), expires_at=excluded.expires_at""",
                ws, p, vault.seal(t.access()), t.refresh() == null ? null : vault.seal(t.refresh()), t.expires());
    }

    private String redirect(Id p) {
        return appUrl + "/connect/callback/" + p.name();
    }

    private static String cut(String s, int max) {
        return s.length() > max ? s.substring(0, max) : s;
    }
}
