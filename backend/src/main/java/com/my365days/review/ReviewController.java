package com.my365days.review;

import com.my365days.core.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.LocalDate;
import java.util.*;
import org.springframework.web.bind.annotation.*;

/** Morning to annual reviews. The summary is built only from recorded data and is editable before approval. */
@RestController
@RequestMapping("/api/reviews")
public class ReviewController {
    public enum Period { MORNING, DAY, WEEK, MONTH, QUARTER, HALF_YEAR, YEAR }

    public record Review(@NotNull Period period, @NotNull LocalDate startDate, @NotNull LocalDate endDate,
                         @Size(max = 4000) String wentWell, @Size(max = 4000) String wentBadly, @Size(max = 4000) String blockers,
                         @Size(max = 4000) String learned, @Size(max = 4000) String stopDoing, @Size(max = 4000) String continueDoing,
                         @Size(max = 4000) String changeNext, @Size(max = 4000) String nextAction, @Size(max = 8000) String summary,
                         boolean approved) {}

    private final Db db;
    private final Current current;

    ReviewController(Db db, Current current) {
        this.db = db;
        this.current = current;
    }

    @GetMapping
    public Map<String, Object> get(@RequestParam Period period, @RequestParam LocalDate start, @RequestParam LocalDate end) {
        if (end.isBefore(start)) throw ApiException.bad("The end date is before the start date");
        UUID ws = current.workspace();
        Map<String, Object> out = new HashMap<>();
        out.put("review", db.find("select * from periodic_review where workspace_id = ? and period = ? and start_date = ?", ws, period, start).orElse(null));
        out.put("evidence", evidence(ws, start, end));
        return out;
    }

    @PutMapping
    public void save(@Valid @RequestBody Review r) {
        db.update("""
                insert into periodic_review(workspace_id, period, start_date, end_date, went_well, went_badly, blockers, learned,
                  stop_doing, continue_doing, change_next, next_action, summary, approved) values (?,?,?,?,?,?,?,?,?,?,?,?,?,?)
                on conflict (workspace_id, period, start_date) do update set end_date=excluded.end_date, went_well=excluded.went_well,
                  went_badly=excluded.went_badly, blockers=excluded.blockers, learned=excluded.learned, stop_doing=excluded.stop_doing,
                  continue_doing=excluded.continue_doing, change_next=excluded.change_next, next_action=excluded.next_action,
                  summary=excluded.summary, approved=excluded.approved""",
                current.workspace(), r.period(), r.startDate(), r.endDate(), r.wentWell(), r.wentBadly(), r.blockers(), r.learned(),
                r.stopDoing(), r.continueDoing(), r.changeNext(), r.nextAction(), r.summary(), r.approved());
    }

    private List<String> evidence(UUID ws, LocalDate from, LocalDate to) {
        List<String> out = new ArrayList<>();
        var blocks = db.rows("select status, count(*)::int as n from time_block where workspace_id = ? and day between ? and ? and status is not null group by status order by status", ws, from, to);
        if (!blocks.isEmpty())
            out.add("Schedule blocks: " + String.join(", ", blocks.stream().map(b -> b.get("n") + " " + b.get("status").toString().toLowerCase(Locale.ROOT).replace('_', ' ')).toList()) + ".");
        for (var t : db.rows("select area, coalesce(sum(planned_hours),0) as planned, coalesce(sum(actual_hours),0) as actual, count(actual_hours)::int as reported from daily_track where workspace_id = ? and day between ? and ? group by area order by area", ws, from, to))
            out.add((Integer) t.get("reported") == 0 ? "%s: %s hours planned, no actual hours recorded.".formatted(t.get("area"), t.get("planned"))
                    : "%s: %s of %s planned hours recorded.".formatted(t.get("area"), t.get("actual"), t.get("planned")));
        var focus = db.one("""
                select count(*)::int as n, coalesce(sum(extract(epoch from (ended_at - started_at)) - paused_seconds),0)::bigint as s,
                       coalesce(sum(distractions),0)::int as d from focus_session
                where workspace_id = ? and ended_at is not null and started_at::date between ? and ?""", ws, from, to);
        if ((Integer) focus.get("n") > 0)
            out.add("Focus: %s sessions, %d minutes, %s distractions.".formatted(focus.get("n"), ((Long) focus.get("s")) / 60, focus.get("d")));
        int done = (Integer) db.one("select count(*)::int as n from task where workspace_id = ? and status = 'DONE' and updated_at::date between ? and ?", ws, from, to).get("n");
        if (done > 0) out.add(done + " tasks completed.");
        for (var m : db.rows("""
                select stream, coalesce(sum(amount) filter (where type='REVENUE'),0) as revenue, coalesce(sum(amount) filter (where type='EXPENSE'),0) as expense
                from financial_entry where workspace_id = ? and day between ? and ? group by stream order by stream""", ws, from, to))
            out.add("%s: revenue %s, expenses %s.".formatted(m.get("stream"), m.get("revenue"), m.get("expense")));
        if (out.isEmpty()) out.add("Nothing was recorded in this period.");
        return out;
    }
}
