package com.my365days.templates;

import com.my365days.core.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

/** Routines shared with everyone on this server. A template holds only times, categories and activity names. */
@RestController
@RequestMapping("/api/templates")
public class TemplateController {
    public record Publish(@NotBlank @Size(max = 80) String routineName, @NotBlank @Size(max = 80) String title, @Size(max = 500) String description) {}

    private static final int HIDE_AFTER_REPORTS = 3;

    private final Db db;
    private final Current current;

    TemplateController(Db db, Current current) {
        this.db = db;
        this.current = current;
    }

    @GetMapping
    public List<Map<String, Object>> list() {
        return db.rows("""
                select t.id, t.title, t.description, t.uses, t.owner_id = ? as mine,
                       jsonb_path_query_array(t.content, '$[0].blocks[*].activity')::text as preview
                from routine_template t
                where t.owner_id = ? or (select count(*) from template_report r where r.template_id = t.id) < ?
                order by t.uses desc, t.created_at desc limit 100""", current.user(), current.user(), HIDE_AFTER_REPORTS);
    }

    @PostMapping
    @Transactional
    public void publish(@Valid @RequestBody Publish p) {
        UUID user = current.user();
        if ((Integer) db.one("select count(*)::int as n from routine_template where owner_id = ?", user).get("n") >= 20)
            throw ApiException.bad("Remove one of your templates before adding another");
        int n = db.update("""
                insert into routine_template(id, owner_id, title, description, content)
                select ?, ?, ?, ?, jsonb_agg(jsonb_build_object('variant', r.variant, 'weekdays', r.weekdays, 'blocks',
                         (select coalesce(jsonb_agg(jsonb_build_object('startMin', b.start_min, 'endMin', b.end_min, 'category', b.category,
                                 'activity', b.activity) order by b.start_min), '[]'::jsonb) from routine_block b where b.routine_id = r.id))
                       order by r.weekdays)
                from routine r where r.workspace_id = ? and r.name = ? having count(*) > 0""",
                UUID.randomUUID(), user, p.title().trim(), p.description(), current.workspace(), p.routineName());
        if (n == 0) throw ApiException.notFound("No routine with that name");
    }

    /** Copies the template into the caller's routines. It stays inactive until they switch to it. */
    @PostMapping("/{id}/use")
    @Transactional
    public Map<String, String> use(@PathVariable UUID id) {
        UUID ws = current.workspace();
        var t = db.one("select title from routine_template where id = ?", id);
        String base = t.get("title") + " (template)", name = base;
        for (int i = 2; db.find("select 1 from routine where workspace_id = ? and name = ?", ws, name).isPresent(); i++) name = base + " " + i;
        db.update("""
                insert into routine(id, workspace_id, name, variant, weekdays)
                select gen_random_uuid(), ?, ?, v->>'variant', (v->>'weekdays')::int
                from routine_template t, jsonb_array_elements(t.content) v where t.id = ?""", ws, name, id);
        db.update("""
                insert into routine_block(id, routine_id, start_min, end_min, category, activity)
                select gen_random_uuid(), r.id, (b->>'startMin')::int, (b->>'endMin')::int, b->>'category', b->>'activity'
                from routine_template t cross join jsonb_array_elements(t.content) v cross join jsonb_array_elements(v->'blocks') b
                join routine r on r.workspace_id = ? and r.name = ? and r.variant = v->>'variant' where t.id = ?""", ws, name, id);
        db.update("update routine_template set uses = uses + 1 where id = ? and owner_id <> ?", id, current.user());
        return Map.of("name", name);
    }

    @PostMapping("/{id}/report")
    public void report(@PathVariable UUID id) {
        db.one("select 1 from routine_template where id = ?", id);
        db.update("insert into template_report(template_id, user_id) values (?,?) on conflict do nothing", id, current.user());
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable UUID id) {
        db.require(db.update("delete from routine_template where id = ? and owner_id = ?", id, current.user()));
    }
}
