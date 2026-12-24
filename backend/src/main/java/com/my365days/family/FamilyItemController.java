package com.my365days.family;

import com.my365days.core.*;
import com.my365days.family.FamilyService.Member;
import com.my365days.family.FamilyService.Role;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.LocalDate;
import java.util.*;
import org.springframework.web.bind.annotation.*;

/** Shared events, tasks and chores, goals, shopping list and notes. */
@RestController
@RequestMapping("/api/family/items")
public class FamilyItemController {
    public enum Kind { EVENT, TASK, GOAL, SHOPPING, NOTE }

    public record Item(@NotNull Kind kind, @NotBlank @Size(max = 200) String title, @Size(max = 2000) String detail, LocalDate day,
                       @Min(0) @Max(1439) Integer startMin, @Min(1) @Max(2880) Integer endMin, UUID assignee) {}
    public record Change(Boolean done, @Min(0) @Max(100) Integer progress) {}

    private final Db db;
    private final FamilyService families;

    FamilyItemController(Db db, FamilyService families) {
        this.db = db;
        this.families = families;
    }

    @GetMapping
    public List<Map<String, Object>> list(@RequestParam Kind kind) {
        return db.rows("""
                select i.id, i.title, i.detail, i.day, i.start_min, i.end_min, i.done, i.progress, i.assignee, i.created_by,
                       m.display_name as assignee_name
                from family_item i left join family_member m on m.id = i.assignee
                where i.family_id = ? and i.kind = ? and (i.kind <> 'EVENT' or i.day >= current_date - 1)
                order by i.done, i.day nulls last, i.start_min nulls last, i.created_at limit 300""", families.member().familyId(), kind);
    }

    @PostMapping
    public void add(@Valid @RequestBody Item i) {
        Member me = families.member();
        boolean teen = me.role() == Role.TEEN && i.kind() != Kind.GOAL && (i.assignee() == null || i.assignee().equals(me.id()));
        FamilyService.allow(me.role().manages() || teen);
        if (i.kind() == Kind.EVENT && i.day() == null) throw ApiException.bad("An event needs a date");
        if (i.startMin() != null && i.endMin() != null && i.endMin() <= i.startMin()) throw ApiException.bad("The end must be after the start");
        if (i.assignee() != null) db.one("select id from family_member where id = ? and family_id = ?", i.assignee(), me.familyId());
        db.update("""
                insert into family_item(id, family_id, kind, title, detail, day, start_min, end_min, assignee, created_by)
                values (?,?,?,?,?,?,?,?,?,?)""",
                UUID.randomUUID(), me.familyId(), i.kind(), i.title().trim(), i.detail(), i.day(), i.startMin(), i.endMin(), i.assignee(), me.id());
    }

    @PatchMapping("/{id}")
    public void change(@PathVariable UUID id, @Valid @RequestBody Change c) {
        Member me = families.member();
        var item = db.one("select kind, assignee, created_by from family_item where id = ? and family_id = ?", id, me.familyId());
        boolean own = me.id().equals(item.get("assignee")) || me.id().equals(item.get("createdBy"));
        FamilyService.allow(me.role().manages() || (c.progress() == null && (own || "SHOPPING".equals(item.get("kind")))));
        db.update("update family_item set done = coalesce(?, done), progress = coalesce(?, progress) where id = ? and family_id = ?",
                c.done(), c.progress(), id, me.familyId());
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable UUID id) {
        Member me = families.member();
        var item = db.one("select created_by from family_item where id = ? and family_id = ?", id, me.familyId());
        FamilyService.allow(me.role().manages() || (me.role() == Role.TEEN && me.id().equals(item.get("createdBy"))));
        db.update("delete from family_item where id = ? and family_id = ?", id, me.familyId());
    }
}
