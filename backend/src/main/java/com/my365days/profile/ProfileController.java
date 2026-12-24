package com.my365days.profile;

import com.my365days.core.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

/** One person can hold several roles at once; each role is a profile. */
@RestController
@RequestMapping("/api/profiles")
public class ProfileController {
    public enum RoleType {
        WORKING_PROFESSIONAL, SENIOR_EXECUTIVE, SOFTWARE_ENGINEER, ENTREPRENEUR, RETAIL_OWNER, FREELANCER, HOMEMAKER,
        SCHOOL_STUDENT, CLASS_6_STUDENT, CLASS_12_STUDENT, COLLEGE_STUDENT, EXAM_ASPIRANT, TEACHER, RETIRED, CUSTOM
    }

    public record Profile(@NotBlank @Size(max = 80) String name, @NotNull RoleType roleType, boolean primary,
                          @Min(0) @Max(1439) int sleepStartMin, @Min(0) @Max(1439) int sleepEndMin,
                          @Min(4) @Max(14) double sleepTargetHours, @Size(max = 500) String coachingStyle,
                          @Size(max = 200) @Pattern(regexp = "[a-z,]*") String areas) {}

    private final Db db;
    private final Current current;

    ProfileController(Db db, Current current) {
        this.db = db;
        this.current = current;
    }

    @GetMapping
    public List<Map<String, Object>> list() {
        return db.rows("""
                select id, name, role_type, is_primary, sleep_start_min, sleep_end_min, sleep_target_hours, coaching_style, areas
                from profile where workspace_id = ? order by is_primary desc, name""", current.workspace());
    }

    @PostMapping
    @Transactional
    public Map<String, Object> create(@Valid @RequestBody Profile p) {
        UUID id = UUID.randomUUID();
        db.update("insert into profile(id, workspace_id, name, role_type) values (?,?,?,?)", id, current.workspace(), p.name(), p.roleType());
        save(id, p);
        return Map.of("id", id);
    }

    @PutMapping("/{id}")
    @Transactional
    public void update(@PathVariable UUID id, @Valid @RequestBody Profile p) {
        save(id, p);
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable UUID id) {
        if (db.update("delete from profile where id = ? and workspace_id = ? and not is_primary", id, current.workspace()) == 0)
            throw ApiException.bad("The primary profile cannot be deleted");
    }

    private void save(UUID id, Profile p) {
        UUID ws = current.workspace();
        if (p.primary()) db.update("update profile set is_primary = false where workspace_id = ? and id <> ?", ws, id);
        db.require(db.update("""
                update profile set name = ?, role_type = ?, is_primary = is_primary or ?, sleep_start_min = ?,
                       sleep_end_min = ?, sleep_target_hours = ?, coaching_style = ?, areas = ?
                where id = ? and workspace_id = ?""",
                p.name(), p.roleType(), p.primary(), p.sleepStartMin(), p.sleepEndMin(), p.sleepTargetHours(), p.coachingStyle(),
                p.areas() == null || p.areas().isEmpty() ? null : p.areas(), id, ws));
    }
}
