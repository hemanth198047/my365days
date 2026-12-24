package com.my365days.family;

import com.my365days.core.*;
import com.my365days.family.FamilyService.Member;
import com.my365days.family.FamilyService.Role;
import java.util.*;
import org.springframework.web.bind.annotation.*;

/** What a parent allows a teenager or child to use. Enforced on the server, not only hidden on screen. */
@RestController
@RequestMapping("/api/family/controls")
public class ControlsController {
    public record Controls(boolean aiAllowed, boolean moneyAllowed) {}

    private final Db db;
    private final FamilyService families;
    private final Current current;

    ControlsController(Db db, FamilyService families, Current current) {
        this.db = db;
        this.families = families;
        this.current = current;
    }

    @GetMapping("/mine")
    public Map<String, Boolean> mine() {
        var row = db.find("select ai_allowed, money_allowed from family_member where workspace_id = ?", current.workspace());
        return Map.of("aiAllowed", row.map(r -> (Boolean) r.get("aiAllowed")).orElse(true),
                "moneyAllowed", row.map(r -> (Boolean) r.get("moneyAllowed")).orElse(true));
    }

    @GetMapping
    public List<Map<String, Object>> list() {
        Member me = parent();
        return db.rows("""
                select id, display_name, role, ai_allowed, money_allowed, guardian_consent_at from family_member
                where family_id = ? and role in ('TEEN','CHILD') order by joined_at""", me.familyId());
    }

    @PutMapping("/{id}")
    public void set(@PathVariable UUID id, @RequestBody Controls c) {
        Member me = parent();
        db.require(db.update("update family_member set ai_allowed = ?, money_allowed = ? where id = ? and family_id = ? and role in ('TEEN','CHILD')",
                c.aiAllowed(), c.moneyAllowed(), id, me.familyId()));
    }

    private Member parent() {
        Member me = families.member();
        FamilyService.allow(me.role() == Role.ADMIN || me.role() == Role.PARENT);
        return me;
    }
}
