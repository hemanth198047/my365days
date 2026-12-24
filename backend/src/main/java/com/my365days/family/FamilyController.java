package com.my365days.family;

import com.my365days.core.*;
import com.my365days.family.FamilyService.Member;
import com.my365days.family.FamilyService.Role;
import com.my365days.planner.DayService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/family")
public class FamilyController {
    public record Create(@NotBlank @Size(max = 80) String name, @NotBlank @Size(max = 60) String displayName) {}
    public record Join(@NotBlank @Size(max = 40) String code, @NotBlank @Size(max = 60) String displayName) {}
    public record Invite(@NotNull Role role, boolean guardianConsent) {}
    public record ChangeRole(@NotNull Role role) {}
    public record Sharing(boolean shareAvailability) {}

    private static final String LETTERS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final com.my365days.billing.Entitlements entitlements;
    private final Db db;
    private final Current current;
    private final FamilyService families;
    private final DayService days;

    FamilyController(Db db, Current current, FamilyService families, DayService days, com.my365days.billing.Entitlements entitlements) {
        this.entitlements = entitlements;
        this.db = db;
        this.current = current;
        this.families = families;
        this.days = days;
    }

    @GetMapping
    public Map<String, Object> get() {
        var me = families.find();
        if (me.isEmpty()) return Map.of("joined", false);
        Member m = me.get();
        return Map.of("joined", true, "me", Map.of("id", m.id(), "role", m.role()),
                "name", db.one("select name from family where id = ?", m.familyId()).get("name"),
                "members", db.rows("select id, display_name, role, share_availability from family_member where family_id = ? order by joined_at", m.familyId()));
    }

    @PostMapping
    @Transactional
    public void create(@Valid @RequestBody Create c) {
        if (families.find().isPresent()) throw ApiException.conflict("You are already in a family");
        entitlements.requireFamily(current.workspace());
        UUID id = UUID.randomUUID();
        db.update("insert into family(id, name) values (?,?)", id, c.name().trim());
        add(id, Role.ADMIN, c.displayName());
    }

    /** The inviter fixes the role, so a new member cannot choose a more powerful one. */
    @PostMapping("/invites")
    public Map<String, Object> invite(@Valid @RequestBody Invite i) {
        Member me = families.member();
        FamilyService.allow(me.role() == Role.ADMIN || (me.role() == Role.PARENT && (i.role() == Role.TEEN || i.role() == Role.CHILD)));
        if (i.role() == Role.CHILD && !i.guardianConsent())
            throw ApiException.bad("Confirm that you are the child's parent or guardian and consent to their account");
        StringBuilder code = new StringBuilder();
        for (int n = 0; n < 12; n++) code.append(LETTERS.charAt(RANDOM.nextInt(LETTERS.length())));
        Instant expires = Instant.now().plus(7, ChronoUnit.DAYS);
        db.update("insert into family_invite(code_hash, family_id, role, expires_at, guardian_consent_at) values (?,?,?,?, case when ? then now() end)",
                hash(code.toString()), me.familyId(), i.role(), expires, i.role() == Role.CHILD);
        return Map.of("code", code.toString(), "expiresAt", expires);
    }

    @PostMapping("/join")
    @Transactional
    public void join(@Valid @RequestBody Join j) {
        if (families.find().isPresent()) throw ApiException.conflict("You are already in a family");
        String key = hash(j.code().trim().toUpperCase(Locale.ROOT));
        var invite = db.find("select family_id, role, guardian_consent_at from family_invite where code_hash = ? and used_at is null and expires_at > now() for update", key)
                .orElseThrow(() -> ApiException.bad("That invitation code is not valid or has expired"));
        db.update("update family_invite set used_at = now() where code_hash = ?", key);
        add((UUID) invite.get("familyId"), Role.valueOf((String) invite.get("role")), j.displayName());
        if ("CHILD".equals(invite.get("role")))
            db.update("update family_member set ai_allowed = false, money_allowed = false, guardian_consent_at = ? where workspace_id = ?",
                    invite.get("guardianConsentAt"), current.workspace());
    }

    @PutMapping("/members/{id}/role")
    @Transactional
    public void role(@PathVariable UUID id, @Valid @RequestBody ChangeRole r) {
        Member me = families.member();
        FamilyService.allow(me.role() == Role.ADMIN);
        if (id.equals(me.id()) && r.role() != Role.ADMIN
                && db.find("select 1 from family_member where family_id = ? and role = 'ADMIN' and id <> ?", me.familyId(), id).isEmpty())
            throw ApiException.bad("Make someone else an administrator first");
        db.require(db.update("update family_member set role = ? where id = ? and family_id = ?", r.role(), id, me.familyId()));
    }

    @DeleteMapping("/members/{id}")
    @Transactional
    public void remove(@PathVariable UUID id) {
        Member me = families.member();
        FamilyService.allow(me.role() == Role.ADMIN && !id.equals(me.id()));
        db.require(db.update("delete from family_member where id = ? and family_id = ?", id, me.familyId()));
    }

    @PostMapping("/leave")
    @Transactional
    public void leave() {
        families.member();
        db.update("update financial_entry set family_id = null where workspace_id = ?", current.workspace());
        families.detach(current.workspace());
    }

    @PutMapping("/sharing")
    public void sharing(@RequestBody Sharing s) {
        db.update("update family_member set share_availability = ? where id = ?", s.shareAvailability(), families.member().id());
    }

    /** Busy times only, for members who switched sharing on. No titles, categories or notes. */
    @GetMapping("/availability")
    public List<Map<String, Object>> availability(@RequestParam LocalDate day) {
        Member me = families.member();
        return db.rows("select display_name, workspace_id from family_member where family_id = ? and share_availability order by joined_at", me.familyId())
                .stream().map(m -> {
                    List<int[]> busy = new ArrayList<>();
                    for (var b : days.blocks((UUID) m.get("workspaceId"), day)) {
                        String c = ((String) b.get("category")).toLowerCase(Locale.ROOT);
                        if (c.contains("sleep") || c.contains("free") || c.contains("rest") || c.contains("buffer")) continue;
                        int start = (Integer) b.get("startMin"), end = (Integer) b.get("endMin");
                        if (!busy.isEmpty() && start <= busy.getLast()[1]) busy.getLast()[1] = Math.max(busy.getLast()[1], end);
                        else busy.add(new int[] {start, end});
                    }
                    return Map.<String, Object>of("name", m.get("displayName"), "busy", busy);
                }).toList();
    }

    @GetMapping("/budget")
    public Map<String, Object> budget(@RequestParam int year, @RequestParam @Min(1) @Max(12) int month) {
        Member me = families.member();
        FamilyService.allow(me.role().manages());
        LocalDate from = LocalDate.of(year, month, 1), to = from.plusMonths(1).minusDays(1);
        return Map.of(
                "lines", db.rows("""
                        select coalesce(b.category, e.stream) as category, b.monthly_limit, coalesce(e.spent, 0) as spent
                        from (select category, monthly_limit from family_budget where family_id = ?) b
                        full join (select stream, sum(amount) as spent from financial_entry
                                   where family_id = ? and type = 'EXPENSE' and day between ? and ? group by stream) e on e.stream = b.category
                        order by 1""", me.familyId(), me.familyId(), from, to),
                "entries", db.rows("""
                        select f.id, f.day, f.stream as category, f.amount, f.note, m.display_name from financial_entry f
                        join family_member m on m.workspace_id = f.workspace_id and m.family_id = f.family_id
                        where f.family_id = ? and f.day between ? and ? order by f.day desc limit 200""", me.familyId(), from, to));
    }

    public record Limit(@NotBlank @Size(max = 80) String category, @NotNull @DecimalMin("0") @Digits(integer = 12, fraction = 2) BigDecimal monthlyLimit) {}
    public record Spend(@NotNull LocalDate day, @NotBlank @Size(max = 80) String category,
                        @NotNull @DecimalMin("0.01") @Digits(integer = 12, fraction = 2) BigDecimal amount, @Size(max = 500) String note) {}

    @PutMapping("/budget")
    public void limit(@Valid @RequestBody Limit l) {
        Member me = families.member();
        FamilyService.allow(me.role() == Role.ADMIN || me.role() == Role.PARENT);
        db.update("""
                insert into family_budget(family_id, category, monthly_limit) values (?,?,?)
                on conflict (family_id, category) do update set monthly_limit = excluded.monthly_limit""",
                me.familyId(), l.category().trim(), l.monthlyLimit());
    }

    /** Recorded as the member's own expense and marked as shared with the family. */
    @PostMapping("/expenses")
    public void spend(@Valid @RequestBody Spend s) {
        Member me = families.member();
        FamilyService.allow(me.role().manages());
        db.update("insert into financial_entry(id, workspace_id, day, stream, type, amount, note, source, family_id) values (?,?,?,?,'EXPENSE',?,?,'FAMILY',?)",
                UUID.randomUUID(), current.workspace(), s.day(), s.category().trim(), s.amount(), s.note(), me.familyId());
    }

    private void add(UUID family, Role role, String name) {
        db.update("insert into family_member(id, family_id, workspace_id, role, display_name) values (?,?,?,?,?)",
                UUID.randomUUID(), family, current.workspace(), role, name.trim());
    }

    private static String hash(String code) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(code.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
