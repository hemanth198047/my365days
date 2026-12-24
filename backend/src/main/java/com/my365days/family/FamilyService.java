package com.my365days.family;

import com.my365days.core.*;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

/** Family data is reached only through the caller's own membership. Private planner data is never read from here. */
@Service
public class FamilyService {
    public enum Role { ADMIN, PARENT, ADULT, TEEN, CHILD;
        boolean manages() { return this == ADMIN || this == PARENT || this == ADULT; }
    }

    public record Member(UUID id, UUID familyId, Role role) {}

    private final Db db;
    private final Current current;

    FamilyService(Db db, Current current) {
        this.db = db;
        this.current = current;
    }

    public Optional<Member> find() {
        return db.find("select id, family_id, role from family_member where workspace_id = ?", current.workspace())
                .map(m -> new Member((UUID) m.get("id"), (UUID) m.get("familyId"), Role.valueOf((String) m.get("role"))));
    }

    public Member member() {
        return find().orElseThrow(() -> ApiException.notFound("You are not in a family yet"));
    }

    public static void allow(boolean condition) {
        if (!condition) throw new ApiException(HttpStatus.FORBIDDEN, "Your family role does not allow this");
    }

    /** Called before a member leaves or deletes the account, so a family is never left without an administrator. */
    public void detach(UUID workspace) {
        var row = db.find("select id, family_id, role from family_member where workspace_id = ?", workspace);
        if (row.isEmpty()) return;
        UUID family = (UUID) row.get().get("familyId");
        db.update("delete from family_member where id = ?", row.get().get("id"));
        if (db.find("select 1 from family_member where family_id = ? and role = 'ADMIN'", family).isPresent()) return;
        var heir = db.find("select id from family_member where family_id = ? and role in ('PARENT','ADULT') order by role desc, joined_at limit 1", family);
        if (heir.isPresent()) db.update("update family_member set role = 'ADMIN' where id = ?", heir.get().get("id"));
        else db.update("delete from family where id = ?", family);
    }
}
