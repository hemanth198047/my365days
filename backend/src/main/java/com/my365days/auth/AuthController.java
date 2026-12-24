package com.my365days.auth;

import com.my365days.core.*;
import com.my365days.routine.RoutineSeeder;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.DateTimeException;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    public record Register(@Email @NotBlank String email, @Size(min = 10, max = 72) String password,
                           @NotBlank @Size(max = 80) String displayName, String timezone) {}
    public record Login(@NotBlank String email, @NotBlank String password) {}
    public record Refresh(@NotBlank String refreshToken) {}
    public record Tokens(String accessToken, String refreshToken) {}
    public record Account(@NotBlank @Size(max = 80) String displayName, @NotBlank String timezone,
                          @Size(min = 3, max = 3) String currency) {}

    private final Db db;
    private final com.my365days.core.Audit audit;
    private final Current current;
    private final PasswordEncoder passwords;
    private final JwtEncoder jwt;
    private final RoutineSeeder seeder;
    private final long accessMinutes;
    private final long refreshDays;
    private final String dummyHash;

    AuthController(Db db, Current current, PasswordEncoder passwords, JwtEncoder jwt, RoutineSeeder seeder,
                   @Value("${app.access-token-minutes}") long accessMinutes,
                   @Value("${app.refresh-token-days}") long refreshDays, com.my365days.core.Audit audit) {
        this.audit = audit;
        this.db = db;
        this.current = current;
        this.passwords = passwords;
        this.jwt = jwt;
        this.seeder = seeder;
        this.accessMinutes = accessMinutes;
        this.refreshDays = refreshDays;
        this.dummyHash = passwords.encode("not-a-real-password");
    }

    @PostMapping("/register")
    @Transactional
    public Tokens register(@Valid @RequestBody Register r) {
        String email = r.email().trim().toLowerCase(Locale.ROOT);
        if (db.find("select 1 from app_user where email = ?", email).isPresent())
            throw ApiException.conflict("An account with this email already exists");
        UUID user = UUID.randomUUID();
        UUID workspace = UUID.randomUUID();
        db.update("insert into app_user(id, email, password_hash, display_name, timezone) values (?,?,?,?,?)",
                user, email, passwords.encode(r.password()), r.displayName().trim(), zone(r.timezone()));
        db.update("insert into workspace(id, owner_id, name) values (?,?,?)", workspace, user, "Personal");
        db.update("insert into profile(id, workspace_id, name, role_type, is_primary) values (?,?,?,?,true)",
                UUID.randomUUID(), workspace, r.displayName().trim(), "CUSTOM");
        seeder.seed(workspace);
        return issue(user);
    }

    @PostMapping("/login")
    public Tokens login(@Valid @RequestBody Login r, jakarta.servlet.http.HttpServletRequest request) {
        var user = db.find("select id, password_hash from app_user where email = ?", r.email().trim().toLowerCase(Locale.ROOT));
        // Always run one hash comparison so response time does not reveal whether the email exists.
        boolean ok = passwords.matches(r.password(), user.map(u -> (String) u.get("passwordHash")).orElse(dummyHash));
        user.ifPresent(u -> audit.record((UUID) u.get("id"), ok ? "Signed in" : "Failed sign-in", ok ? 200 : 401, request.getRemoteAddr()));
        if (user.isEmpty() || !ok) throw new ApiException(HttpStatus.UNAUTHORIZED, "Email or password is incorrect");
        return issue((UUID) user.get().get("id"));
    }

    /** Refresh tokens are single use. */
    @PostMapping("/refresh")
    public Tokens refresh(@Valid @RequestBody Refresh r) {
        var row = db.find("delete from refresh_token where token_hash = ? returning user_id, expires_at", hash(r.refreshToken()))
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Sign in again"));
        if (((Instant) row.get("expiresAt")).isBefore(Instant.now()))
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Sign in again");
        return issue((UUID) row.get("userId"));
    }

    @PostMapping("/logout")
    public void logout(@Valid @RequestBody Refresh r) {
        db.update("delete from refresh_token where token_hash = ?", hash(r.refreshToken()));
    }

    public record Password(@NotBlank String current, @Size(min = 10, max = 72) @NotBlank String next) {}

    /** Changing the password signs out every other device once its short-lived access token runs out. */
    @PostMapping("/password")
    @Transactional
    public Tokens password(@Valid @RequestBody Password p) {
        UUID user = this.current.user();
        var row = db.one("select password_hash from app_user where id = ?", user);
        if (!passwords.matches(p.current(), (String) row.get("passwordHash"))) throw ApiException.bad("The current password is incorrect");
        db.update("update app_user set password_hash = ? where id = ?", passwords.encode(p.next()), user);
        db.update("delete from refresh_token where user_id = ?", user);
        return issue(user);
    }

    @GetMapping("/me")
    public Map<String, Object> me() {
        return db.one("select id, email, display_name, timezone, currency from app_user where id = ?", current.user());
    }

    @PutMapping("/me")
    public Map<String, Object> update(@Valid @RequestBody Account a) {
        db.update("update app_user set display_name = ?, timezone = ?, currency = ? where id = ?",
                a.displayName(), zone(a.timezone()), a.currency() == null ? "INR" : a.currency().toUpperCase(Locale.ROOT), current.user());
        return me();
    }

    private static String zone(String z) {
        if (z == null || z.isBlank()) return "Asia/Kolkata";
        try {
            return ZoneId.of(z).getId();
        } catch (DateTimeException e) {
            throw ApiException.bad("Unknown time zone");
        }
    }

    private Tokens issue(UUID user) {
        Instant now = Instant.now();
        var claims = JwtClaimsSet.builder().subject(user.toString()).issuedAt(now)
                .expiresAt(now.plus(Duration.ofMinutes(accessMinutes))).build();
        String access = jwt.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        String refresh = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        db.update("insert into refresh_token(token_hash, user_id, expires_at) values (?,?,?)",
                hash(refresh), user, now.plus(Duration.ofDays(refreshDays)));
        return new Tokens(access, refresh);
    }

    private static String hash(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
