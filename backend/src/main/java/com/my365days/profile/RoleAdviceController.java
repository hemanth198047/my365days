package com.my365days.profile;

import com.my365days.core.*;
import java.util.*;
import org.springframework.web.bind.annotation.*;

/** Plain suggestions for a role, based only on what is missing from the records. */
@RestController
public class RoleAdviceController {
    private record Check(String sql, String advice) {}

    private final Db db;
    private final Current current;

    RoleAdviceController(Db db, Current current) {
        this.db = db;
        this.current = current;
    }

    @GetMapping("/api/profiles/{id}/advice")
    public List<String> advice(@PathVariable UUID id) {
        UUID ws = current.workspace();
        String role = (String) db.one("select role_type from profile where id = ? and workspace_id = ?", id, ws).get("roleType");
        List<Check> checks = new ArrayList<>();
        checks.add(new Check("select 1 from goal where workspace_id = ? and status not in ('ACHIEVED','CANCELLED')", "Set one goal for this role, with a date."));
        checks.add(new Check("select 1 from routine where workspace_id = ? and active", "Activate a routine so each day has a starting shape."));
        if (role.contains("STUDENT") || role.equals("EXAM_ASPIRANT")) {
            checks.add(record("subject", "Add your subjects, then marks can show which need work."));
            checks.add(record("exam", "Add exam dates to see the days left."));
            checks.add(record("flashcard", "Make a few flashcards and test yourself instead of re-reading."));
        }
        if (Set.of("WORKING_PROFESSIONAL", "SENIOR_EXECUTIVE", "SOFTWARE_ENGINEER", "TEACHER").contains(role)) {
            checks.add(record("achievement", "Write down one achievement a week; reviews become much easier."));
            checks.add(record("skill", "List the skills your next step needs, with where you are now."));
        }
        if (Set.of("ENTREPRENEUR", "RETAIL_OWNER", "FREELANCER").contains(role)) {
            checks.add(record("business", "Add each business separately so their records stay apart."));
            checks.add(record("checklist", "Make a short daily checklist for opening and closing."));
            checks.add(new Check("select 1 from financial_target where workspace_id = ?", "Set an income target under Money."));
        }
        if (role.equals("HOMEMAKER") || role.equals("RETIRED")) checks.add(record("habit", "Choose one or two habits to keep."));
        List<String> out = new ArrayList<>();
        for (Check c : checks) if (db.find(c.sql() + " limit 1", ws).isEmpty()) out.add(c.advice());
        return out;
    }

    private static Check record(String type, String advice) {
        // The type is a constant from this class.
        return new Check("select 1 from module_record where workspace_id = ? and type = '" + type + "'", advice);
    }
}
