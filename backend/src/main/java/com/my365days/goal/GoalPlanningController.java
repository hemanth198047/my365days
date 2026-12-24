package com.my365days.goal;

import com.my365days.ai.PlanProposal;
import com.my365days.core.*;
import com.my365days.planner.PlannerController;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.*;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/** Turning a goal into a plan: what it needs, whether it fits, its quarters and months, coming sessions and files. */
@RestController
@RequestMapping("/api/goals/{goalId}")
public class GoalPlanningController {
    public record Resources(@DecimalMin("0") @Digits(integer = 12, fraction = 2) BigDecimal budget,
                            @Size(max = 2000) String resources, @Size(max = 1000) String skills) {}
    public record Sessions(@DecimalMin("0.5") @DecimalMax("60") double hoursPerWeek, @Min(1) @Max(12) int weeks) {}

    private static final int MAX_FILE = 2 * 1024 * 1024, MAX_FILES = 20;

    private final Db db;
    private final Current current;
    private final PlannerController planner;

    GoalPlanningController(Db db, Current current, PlannerController planner) {
        this.db = db;
        this.current = current;
        this.planner = planner;
    }

    @GetMapping("/plan")
    public Map<String, Object> plan(@PathVariable UUID goalId) {
        var goal = own(goalId);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("budget", goal.get("budget"));
        out.put("resources", goal.get("resources"));
        out.put("skills", goal.get("skills"));
        out.put("spent", db.one("select coalesce(sum(amount), 0) as spent from financial_entry where goal_id = ? and type = 'EXPENSE'", goalId).get("spent"));
        out.put("files", db.rows("select id, name, size, at from goal_file where goal_id = ? order by at desc", goalId));
        return out;
    }

    @PutMapping("/resources")
    public void resources(@PathVariable UUID goalId, @Valid @RequestBody Resources r) {
        own(goalId);
        db.update("update goal set budget = ?, resources = ?, skills = ? where id = ?", r.budget(), r.resources(), r.skills(), goalId);
    }

    /**
     * Compares the work left with the open time in the schedule and, when it does not fit, offers concrete alternatives.
     * totalHours overrides the sum of task estimates for goals that are measured in hours.
     */
    @GetMapping("/feasibility")
    public Map<String, Object> feasibility(@PathVariable UUID goalId, @RequestParam(required = false) Double totalHours) {
        var goal = own(goalId);
        LocalDate today = today();
        LocalDate due = (LocalDate) goal.get("dueDate");
        if (due == null || due.isBefore(today)) throw ApiException.bad("Give the goal a due date in the future first");
        if (totalHours != null && (totalHours <= 0 || totalHours > 20_000)) throw ApiException.bad("Enter a sensible number of hours");
        var tasks = db.rows("""
                select title, coalesce(estimate_min, 30) as minutes, priority from task
                where goal_id = ? and status in ('TODO','IN_PROGRESS') order by priority desc, due_date desc nulls first""", goalId);
        double needed = totalHours != null ? totalHours : tasks.stream().mapToInt(t -> (Integer) t.get("minutes")).sum() / 60.0;
        double weeks = Math.max(1, ChronoUnit.DAYS.between(today, due) + 1) / 7.0;
        double open = planner.weeklyCapacity(current.workspace(), today.plusDays(1)) / 60.0;
        double perWeek = needed / weeks, available = open * weeks * 0.85;
        List<String> options = new ArrayList<>();
        boolean fits = needed <= available;
        if (needed == 0) options.add("There is no estimated work on this goal yet. Add tasks or enter the total hours.");
        else if (!fits) {
            if (open > 0) options.add("Move the due date to " + today.plusDays((long) Math.ceil(needed / (open * 0.85) * 7)) + " and keep the same weekly time.");
            options.add("Keep the date and free about %.1f more hours a week, without cutting sleep.".formatted(Math.max(0, perWeek / 0.85 - open)));
            options.add("Keep the date and time, and reduce the scope to about %.0f hours of the %.0f.".formatted(available, needed));
            double cut = 0;
            List<String> drop = new ArrayList<>();
            for (var t : tasks) {
                if (totalHours != null || cut >= needed - available || drop.size() == 5) break;
                cut += (Integer) t.get("minutes") / 60.0;
                drop.add((String) t.get("title"));
            }
            if (!drop.isEmpty()) options.add("Lowest priority tasks to drop or delegate first: " + String.join(", ", drop) + ".");
        }
        return Map.of("neededHours", round(needed), "hoursPerWeek", round(perWeek), "openHoursPerWeek", round(open), "weeks", round(weeks),
                "fits", fits, "options", options, "assumption", "Uses the open time of the coming week for every week and keeps 15% free for the unexpected.");
    }

    @GetMapping("/breakdown")
    public List<Breakdown.Step> preview(@PathVariable UUID goalId) {
        var goal = own(goalId);
        LocalDate from = (LocalDate) goal.get("startDate"), to = (LocalDate) goal.get("dueDate");
        if (from == null || to == null) throw ApiException.bad("Give the goal a start and due date first");
        if (ChronoUnit.DAYS.between(from, to) > 366 * 5) throw ApiException.bad("Break goals longer than five years into yearly goals first");
        if (GoalController.Level.valueOf((String) goal.get("level")).ordinal() > GoalController.Level.HALF_YEAR.ordinal())
            throw ApiException.bad("Only goals of half a year or longer are split into quarters");
        var measures = db.rows("select title, unit, current_value, target_value from key_result where goal_id = ? order by title", goalId).stream()
                .map(r -> new Breakdown.Measure((String) r.get("title"), (String) r.get("unit"), (BigDecimal) r.get("currentValue"), (BigDecimal) r.get("targetValue"))).toList();
        return Breakdown.of((String) goal.get("title"), from, to, measures);
    }

    @PostMapping("/breakdown")
    @Transactional
    public Map<String, Integer> apply(@PathVariable UUID goalId) {
        var quarters = preview(goalId);
        if (db.find("select 1 from goal where parent_id = ? and level in ('QUARTER','MONTH')", goalId).isPresent())
            throw ApiException.conflict("This goal already has quarterly or monthly steps");
        int added = 0;
        for (var q : quarters) {
            UUID quarter = add(goalId, q);
            added++;
            for (var m : q.steps()) {
                add(quarter, m);
                added++;
            }
        }
        return Map.of("added", added);
    }

    /** Adds weekly working sessions after the last ones, four weeks at a time. */
    @PostMapping("/sessions")
    @Transactional
    public Map<String, Integer> sessions(@PathVariable UUID goalId, @Valid @RequestBody Sessions s) {
        var goal = own(goalId);
        LocalDate today = today();
        LocalDate last = (LocalDate) db.one("select max(due_date) as d from task where goal_id = ?", goalId).get("d");
        LocalDate from = last != null && !last.isBefore(today) ? last.plusDays(1) : today;
        LocalDate due = (LocalDate) goal.get("dueDate");
        LocalDate to = from.plusWeeks(s.weeks()).minusDays(1);
        if (due != null && due.isBefore(to)) to = due;
        if (to.isBefore(from)) throw ApiException.bad("Sessions already reach the due date");
        int added = 0;
        for (LocalDate chunk = from; !chunk.isAfter(to); chunk = chunk.plusWeeks(4)) {
            LocalDate end = chunk.plusWeeks(4).minusDays(1);
            for (var t : PlanProposal.sessions((String) goal.get("title"), chunk, end.isBefore(to) ? end : to, s.hoursPerWeek())) {
                db.update("insert into task(id, workspace_id, goal_id, title, start_date, due_date, estimate_min) values (?,?,?,?,?,?,?)",
                        UUID.randomUUID(), current.workspace(), goalId, t.title(), t.startDate(), t.dueDate(), t.estimateMin());
                added++;
            }
        }
        return Map.of("added", added);
    }

    @PostMapping("/files")
    public void upload(@PathVariable UUID goalId, @RequestParam("file") MultipartFile file) throws IOException {
        own(goalId);
        if (file.isEmpty() || file.getSize() > MAX_FILE) throw ApiException.bad("Choose a file up to 2 MB");
        if ((Integer) db.one("select count(*)::int as n from goal_file where goal_id = ?", goalId).get("n") >= MAX_FILES)
            throw ApiException.bad("A goal can hold " + MAX_FILES + " files");
        String name = Optional.ofNullable(file.getOriginalFilename()).orElse("file").replaceAll("[\\p{Cntrl}/\\\\]", "_");
        db.update("insert into goal_file(id, goal_id, name, size, data) values (?,?,?,?,?)", UUID.randomUUID(), goalId,
                name.substring(0, Math.min(150, name.length())), (int) file.getSize(), file.getBytes());
    }

    /** Always downloaded as plain bytes, so an uploaded page can never run in the app's origin. */
    @GetMapping("/files/{id}")
    public ResponseEntity<byte[]> download(@PathVariable UUID goalId, @PathVariable UUID id) {
        own(goalId);
        var f = db.one("select name, data from goal_file where id = ? and goal_id = ?", id, goalId);
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_OCTET_STREAM)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename((String) f.get("name"), java.nio.charset.StandardCharsets.UTF_8).build().toString())
                .header("X-Content-Type-Options", "nosniff")
                .body((byte[]) f.get("data"));
    }

    @DeleteMapping("/files/{id}")
    public void remove(@PathVariable UUID goalId, @PathVariable UUID id) {
        own(goalId);
        db.require(db.update("delete from goal_file where id = ? and goal_id = ?", id, goalId));
    }

    private UUID add(UUID parent, Breakdown.Step s) {
        UUID id = UUID.randomUUID();
        String title = s.title().substring(0, Math.min(200, s.title().length()));
        db.update("insert into goal(id, workspace_id, parent_id, title, level, success_criteria, start_date, due_date) values (?,?,?,?,?,?,?,?)",
                id, current.workspace(), parent, title, s.level(), s.criteria(), s.start(), s.due());
        return id;
    }

    private static double round(double v) {
        return Math.round(v * 10) / 10.0;
    }

    private LocalDate today() {
        return LocalDate.now(ZoneId.of((String) db.one("select timezone from app_user where id = ?", current.user()).get("timezone")));
    }

    private Map<String, Object> own(UUID goal) {
        return db.one("select title, level, start_date, due_date, budget, resources, skills from goal where id = ? and workspace_id = ?", goal, current.workspace());
    }
}
