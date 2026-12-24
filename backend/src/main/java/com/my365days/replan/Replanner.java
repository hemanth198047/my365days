package com.my365days.replan;

import com.my365days.planner.Category;
import java.time.LocalDate;
import java.util.*;

/**
 * Pure scheduling logic. Rules: sleep, locked blocks and blocks with recorded actuals never move; displaced work goes
 * only into flexible or empty daytime slots; whatever does not fit is reported, never squeezed into sleep.
 */
public final class Replanner {
    public record Block(UUID id, int startMin, int endMin, String category, String activity, String status,
                        String actualNote, Integer actualMin, boolean locked, String source, UUID taskId) {
        Block at(int start, int end) {
            return new Block(UUID.randomUUID(), start, end, category, activity, null, null, null, false, "REPLAN", taskId);
        }
        boolean fixed() {
            return locked || status != null || Category.isSleep(category);
        }
    }

    public record Result(Map<LocalDate, List<Block>> after, List<String> explanation) {}

    private record Piece(Block source, int minutes) {}

    private static final int DAY_START = 6 * 60, DAY_END = 22 * 60, SMALLEST = 15;

    private Replanner() {}

    /** @param days the affected date first, then later dates that may take displaced work */
    public static Result plan(LinkedHashMap<LocalDate, List<Block>> days, int start, int end, String title) {
        LocalDate today = days.keySet().iterator().next();
        List<String> why = new ArrayList<>();
        Map<LocalDate, List<Block>> after = new LinkedHashMap<>();
        days.forEach((d, b) -> after.put(d, new ArrayList<>(b)));
        List<Piece> displaced = new ArrayList<>();
        List<Block> todays = after.get(today);

        for (Block b : days.get(today)) {
            int overlap = Math.min(end, b.endMin()) - Math.max(start, b.startMin());
            if (overlap <= 0) continue;
            if (b.fixed()) {
                why.add("Conflict: '" + b.activity() + "' is " + (Category.isSleep(b.category()) ? "sleep time" : b.locked() ? "a fixed commitment" : "already recorded")
                        + " and was left in place. The new event overlaps it.");
                continue;
            }
            todays.remove(b);
            if (b.startMin() < start) todays.add(b.at(b.startMin(), start));
            if (b.endMin() > end) todays.add(b.at(end, b.endMin()));
            if (b.taskId() != null || Category.workMinutes(b.category(), 60) > 0) displaced.add(new Piece(b, overlap));
            else why.add("'" + b.activity() + "' is shortened by " + overlap + " minutes and not moved.");
        }
        todays.add(new Block(UUID.randomUUID(), start, end, "Unplanned event", title, null, null, null, true, "REPLAN", null));

        for (Piece piece : displaced) {
            int left = piece.minutes();
            for (var entry : after.entrySet()) {
                LocalDate day = entry.getKey();
                if (entry.getValue().isEmpty()) continue;
                int from = day.equals(today) ? end : DAY_START;
                while (left >= SMALLEST) {
                    int[] slot = slot(entry.getValue(), from, Math.min(left, 60));
                    if (slot == null) break;
                    int take = Math.min(left, slot[1] - slot[0]);
                    occupy(entry.getValue(), slot[0], slot[0] + take);
                    entry.getValue().add(piece.source().at(slot[0], slot[0] + take));
                    why.add("Moved %d minutes of '%s' to %s at %02d:%02d.".formatted(take, piece.source().activity(), day, slot[0] / 60, slot[0] % 60));
                    left -= take;
                }
                if (left < SMALLEST) break;
            }
            if (left > 0) why.add("No free time for %d minutes of '%s'. Drop it or reschedule it yourself; sleep is not reduced.".formatted(left, piece.source().activity()));
        }
        if (displaced.isEmpty()) why.add("No movable work was displaced.");
        after.values().forEach(list -> list.sort(Comparator.comparingInt(Block::startMin)));
        return new Result(after, why);
    }

    /** First run of at least SMALLEST free minutes: a gap or a flexible block, inside waking hours. */
    private static int[] slot(List<Block> blocks, int from, int want) {
        int runStart = -1;
        for (int m = from; m <= DAY_END; m++) {
            int minute = m;
            boolean free = m < DAY_END && blocks.stream().filter(b -> minute >= b.startMin() && minute < b.endMin())
                    .allMatch(b -> !b.fixed() && Category.isFlexible(b.category()));
            if (free && runStart < 0) runStart = m;
            if (runStart >= 0 && (!free || m - runStart >= want)) {
                if (m - runStart >= SMALLEST) return new int[]{runStart, m};
                runStart = -1;
            }
        }
        return null;
    }

    private static void occupy(List<Block> blocks, int start, int end) {
        for (Block b : List.copyOf(blocks)) {
            if (Math.min(end, b.endMin()) <= Math.max(start, b.startMin())) continue;
            blocks.remove(b);
            if (b.startMin() < start) blocks.add(b.at(b.startMin(), start));
            if (b.endMin() > end) blocks.add(b.at(end, b.endMin()));
        }
    }
}
