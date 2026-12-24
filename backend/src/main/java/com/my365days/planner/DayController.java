package com.my365days.planner;

import com.my365days.core.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.LocalDate;
import java.util.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/days/{day}")
public class DayController {
    public enum BlockStatus { COMPLETE, PARTIAL, SKIPPED, RESCHEDULED, IN_PROGRESS }

    public record Block(@Min(0) @Max(1439) int startMin, @Min(1) @Max(2880) int endMin,
                        @NotBlank @Size(max = 80) String category, @NotBlank @Size(max = 1000) String activity,
                        BlockStatus status, @Size(max = 2000) String actualNote, @Min(0) @Max(1440) Integer actualMin,
                        boolean locked, UUID taskId) {}

    private final Db db;
    private final Current current;
    private final DayService days;

    DayController(Db db, Current current, DayService days) {
        this.db = db;
        this.current = current;
        this.days = days;
    }

    @GetMapping
    public Map<String, Object> get(@PathVariable LocalDate day) {
        UUID ws = current.workspace();
        return Map.of("day", day, "stored", days.stored(ws, day), "blocks", days.blocks(ws, day));
    }

    /** Stores the routine preview so individual blocks can be tracked. */
    @PostMapping("/materialize")
    public Map<String, Object> materialize(@PathVariable LocalDate day) {
        days.materialize(current.workspace(), day);
        return get(day);
    }

    @PostMapping("/blocks")
    @Transactional
    public Map<String, Object> add(@PathVariable LocalDate day, @Valid @RequestBody Block b) {
        UUID ws = current.workspace();
        days.materialize(ws, day);
        UUID id = UUID.randomUUID();
        check(ws, day, id, b);
        db.update("""
                insert into time_block(start_min, end_min, category, activity, status, actual_note, actual_min, locked, task_id,
                  id, workspace_id, day) values (?,?,?,?,?,?,?,?,?,?,?,?)""", values(ws, b, id, day));
        return Map.of("id", id);
    }

    public record Progress(@Min(0) @Max(2879) int startMin, @Pattern(regexp = "IN_PROGRESS|COMPLETE|PARTIAL|SKIPPED") String status,
                           @Size(max = 2000) String note, @Min(0) @Max(1440) Integer actualMin) {}

    /** Records progress by start time, so it works on a computed day and can be queued while offline. */
    @PostMapping("/progress")
    @Transactional
    public void progress(@PathVariable LocalDate day, @Valid @RequestBody Progress p) {
        UUID ws = current.workspace();
        days.materialize(ws, day);
        db.require(db.update("""
                update time_block set status = coalesce(?, status), actual_note = coalesce(?, actual_note), actual_min = coalesce(?, actual_min)
                where workspace_id = ? and day = ? and start_min = ?""", p.status(), p.note(), p.actualMin(), ws, day, p.startMin()));
    }

    public record Move(@Min(0) @Max(1439) int startMin) {}

    /**
     * Moves a block to a new start time. It goes into free space, or swaps places with a block of the same length.
     * Recorded and fixed blocks stay where they are.
     */
    @PostMapping("/blocks/{id}/move")
    @Transactional
    public void move(@PathVariable LocalDate day, @PathVariable UUID id, @Valid @RequestBody Move m) {
        UUID ws = current.workspace();
        var b = db.one("select start_min, end_min, status, locked from time_block where id = ? and workspace_id = ? and day = ? for update", id, ws, day);
        if (b.get("status") != null || Boolean.TRUE.equals(b.get("locked"))) throw ApiException.conflict("Recorded and fixed blocks cannot be moved");
        int from = (Integer) b.get("startMin"), length = (Integer) b.get("endMin") - from, to = m.startMin(), end = to + length;
        var inTheWay = db.rows("""
                select id, day, activity, start_min, end_min, status, locked from time_block
                where workspace_id = ? and id <> ? and day between ? and ?
                  and (day - ?::date) * 1440 + start_min < ? and (day - ?::date) * 1440 + end_min > ?""",
                ws, id, day.minusDays(1), day.plusDays(1), day, end, day, to);
        if (!inTheWay.isEmpty()) {
            var other = inTheWay.get(0);
            boolean swap = inTheWay.size() == 1 && day.equals(other.get("day")) && other.get("status") == null
                    && !Boolean.TRUE.equals(other.get("locked")) && (Integer) other.get("startMin") == to && (Integer) other.get("endMin") == end;
            if (!swap) throw ApiException.conflict("No room there. In the way: " + other.get("activity"));
            db.update("update time_block set start_min = ?, end_min = ? where id = ?", from, from + length, other.get("id"));
        }
        db.update("update time_block set start_min = ?, end_min = ? where id = ?", to, end, id);
    }

    @PutMapping("/blocks/{id}")
    @Transactional
    public void update(@PathVariable LocalDate day, @PathVariable UUID id, @Valid @RequestBody Block b) {
        UUID ws = current.workspace();
        check(ws, day, id, b);
        db.require(db.update("""
                update time_block set start_min=?, end_min=?, category=?, activity=?, status=?, actual_note=?, actual_min=?,
                  locked=?, task_id=? where id=? and workspace_id=? and day=?""", values(ws, b, id, day)));
    }

    /** Lengthens a block by taking time from the one after it. Never takes sleep, fixed or recorded time. */
    @PostMapping("/blocks/{id}/extend")
    @Transactional
    public void extend(@PathVariable LocalDate day, @PathVariable UUID id, @RequestParam @Min(5) @Max(120) int minutes) {
        if (minutes < 5 || minutes > 120) throw ApiException.bad("Extend by 5 to 120 minutes");
        UUID ws = current.workspace();
        var block = db.one("select end_min from time_block where id = ? and workspace_id = ? and day = ? for update", id, ws, day);
        int end = (Integer) block.get("endMin"), newEnd = end + minutes;
        if (newEnd > 2880) throw ApiException.bad("A block cannot run that long");
        // Positions are minutes from this day's midnight, so the next day's blocks are offset by 1440.
        var inTheWay = db.rows("""
                select id, activity, category, locked, status, (day - ?::date) * 1440 + start_min as s, (day - ?::date) * 1440 + end_min as e
                from time_block where workspace_id = ? and id <> ? and day between ? and ?
                  and (day - ?::date) * 1440 + start_min < ? and (day - ?::date) * 1440 + end_min > ?""",
                day, day, ws, id, day, day.plusDays(1), day, newEnd, day, end);
        for (var b : inTheWay) {
            boolean movable = !Boolean.TRUE.equals(b.get("locked")) && b.get("status") == null
                    && !Category.isSleep((String) b.get("category")) && ((Number) b.get("e")).intValue() > newEnd;
            if (!movable) throw ApiException.conflict("Cannot extend into: " + b.get("activity"));
            db.update("update time_block set start_min = start_min + ? where id = ?", newEnd - ((Number) b.get("s")).intValue(), b.get("id"));
        }
        db.update("update time_block set end_min = ? where id = ?", newEnd, id);
    }

    @DeleteMapping("/blocks/{id}")
    public void delete(@PathVariable LocalDate day, @PathVariable UUID id) {
        if (db.update("delete from time_block where id = ? and workspace_id = ? and day = ? and status is null",
                id, current.workspace(), day) == 0)
            throw ApiException.bad("Blocks with recorded actuals are kept as history and cannot be deleted");
    }

    private Object[] values(UUID ws, Block b, UUID id, LocalDate day) {
        return new Object[]{b.startMin(), b.endMin(), b.category(), b.activity(), b.status(), b.actualNote(),
                b.actualMin(), b.locked(), b.taskId(), id, ws, day};
    }

    /** Rejects overlaps, including blocks that cross midnight from the previous day or into the next one. */
    private void check(UUID ws, LocalDate day, UUID id, Block b) {
        if (b.endMin() <= b.startMin()) throw ApiException.bad("The end time must be after the start time");
        if (b.taskId() != null) db.one("select 1 from task where id = ? and workspace_id = ?", b.taskId(), ws);
        var clash = db.find("""
                select activity from time_block
                where workspace_id = ? and id <> ? and day between ? and ?
                  and (day - ?::date) * 1440 + start_min < ? and (day - ?::date) * 1440 + end_min > ?
                limit 1""", ws, id, day.minusDays(1), day.plusDays(1), day, b.endMin(), day, b.startMin());
        if (clash.isPresent()) throw ApiException.conflict("Overlaps with: " + clash.get().get("activity"));
    }
}
