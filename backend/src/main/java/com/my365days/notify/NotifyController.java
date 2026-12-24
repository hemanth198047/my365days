package com.my365days.notify;

import com.my365days.core.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

/** Password reset, email verification and notification choices. */
@RestController
@RequestMapping("/api")
public class NotifyController {
    public record Forgot(@Email @NotBlank String email) {}
    public record Reset(@NotBlank @Size(max = 100) String token, @Size(min = 10, max = 72) @NotBlank String password) {}
    public record Verify(@NotBlank @Size(max = 100) String token) {}
    public record Preferences(boolean emailReminders) {}
    public record Target(@NotBlank @Pattern(regexp = "WEB|EXPO") String kind, @NotBlank @Size(max = 1000) String address) {}

    private final Db db;
    private final com.my365days.core.Audit audit;
    private final Current current;
    private final Mailer mail;
    private final Push push;
    private final PasswordEncoder passwords;
    private final String appUrl;

    NotifyController(Db db, Current current, Mailer mail, Push push, PasswordEncoder passwords, @Value("${app-url}") String appUrl, com.my365days.core.Audit audit) {
        this.audit = audit;
        this.db = db;
        this.current = current;
        this.mail = mail;
        this.push = push;
        this.passwords = passwords;
        this.appUrl = appUrl.replaceAll("/+$", "");
    }

    /** Answers the same way whether or not the address has an account. */
    @PostMapping("/auth/forgot")
    public Map<String, Boolean> forgot(@Valid @RequestBody Forgot f) {
        if (!mail.configured()) return Map.of("available", false);
        db.find("select id, email from app_user where email = ?", f.email().trim().toLowerCase(Locale.ROOT)).ifPresent(u -> {
            // Sent in the background so the response time is the same for unknown addresses.
            Thread.startVirtualThread(() -> link((UUID) u.get("id"), (String) u.get("email"), "RESET", Duration.ofMinutes(30),
                    "Reset your My365Days password", "/reset#"));
        });
        return Map.of("available", true);
    }

    @PostMapping("/auth/reset")
    @Transactional
    public void reset(@Valid @RequestBody Reset r, jakarta.servlet.http.HttpServletRequest request) {
        UUID user = consume(r.token(), "RESET");
        db.update("update app_user set password_hash = ?, email_verified_at = coalesce(email_verified_at, now()) where id = ?",
                passwords.encode(r.password()), user);
        db.update("delete from refresh_token where user_id = ?", user);
        db.update("delete from push_target where user_id = ?", user);
        audit.record(user, "Password reset", 200, request.getRemoteAddr());
    }

    @PostMapping("/auth/verify")
    @Transactional
    public void verify(@Valid @RequestBody Verify v) {
        db.update("update app_user set email_verified_at = now() where id = ?", consume(v.token(), "VERIFY"));
    }

    @GetMapping("/notifications")
    public Map<String, Object> status() {
        var u = db.one("select email_verified_at, email_reminders from app_user where id = ?", current.user());
        return Map.of("email", mail.configured(), "verified", u.get("emailVerifiedAt") != null, "emailReminders", u.get("emailReminders"),
                "webPush", push.web(), "publicKey", push.publicKey(), "mobilePush", push.expo());
    }

    @PostMapping("/notifications/verify-email")
    public void sendVerification() {
        if (!mail.configured()) throw ApiException.bad("Email is not set up on this server");
        UUID user = current.user();
        var u = db.one("select email from app_user where id = ?", user);
        if (!link(user, (String) u.get("email"), "VERIFY", Duration.ofDays(2), "Confirm your email for My365Days", "/verify#"))
            throw ApiException.bad("The email could not be sent. Try again in a few minutes.");
    }

    @PutMapping("/notifications")
    public void preferences(@RequestBody Preferences p) {
        if (p.emailReminders() && db.find("select 1 from app_user where id = ? and email_verified_at is not null", current.user()).isEmpty())
            throw ApiException.bad("Confirm your email address first");
        db.update("update app_user set email_reminders = ? where id = ?", p.emailReminders(), current.user());
    }

    @PostMapping("/notifications/targets")
    public void subscribe(@Valid @RequestBody Target t) {
        boolean ok = t.kind().equals("WEB") ? push.web() && push.allowed(t.address())
                : push.expo() && t.address().matches("(Expo|Exponent)PushToken\\[[\\w-]+]");
        if (!ok) throw ApiException.bad("That notification address cannot be used on this server");
        db.update("insert into push_target(user_id, kind, address) values (?,?,?) on conflict (kind, address) do update set user_id = excluded.user_id",
                current.user(), t.kind(), t.address());
    }

    @PostMapping("/notifications/targets/remove")
    public void unsubscribe(@Valid @RequestBody Target t) {
        db.update("delete from push_target where user_id = ? and kind = ? and address = ?", current.user(), t.kind(), t.address());
    }

    /** At most one email of each kind every two minutes per account. */
    private boolean link(UUID user, String email, String purpose, Duration life, String subject, String path) {
        if (db.find("select 1 from email_token where user_id = ? and purpose = ? and created_at > now() - interval '2 minutes'", user, purpose).isPresent())
            return false;
        db.update("delete from email_token where user_id = ? and purpose = ?", user, purpose);
        String token = Tokens.random();
        db.update("insert into email_token(token_hash, user_id, purpose, expires_at) values (?,?,?,?)",
                Tokens.hash(token), user, purpose, Instant.now().plus(life));
        // The token sits after '#', which browsers do not send to servers or put in access logs.
        return mail.send(email, subject, "Open this link:\n" + appUrl + path + token + "\n\nIf you did not ask for this, ignore this message.");
    }

    private UUID consume(String token, String purpose) {
        return (UUID) db.find("delete from email_token where token_hash = ? and purpose = ? and expires_at > now() returning user_id",
                Tokens.hash(token), purpose).orElseThrow(() -> ApiException.bad("That link is not valid or has expired")).get("userId");
    }
}
