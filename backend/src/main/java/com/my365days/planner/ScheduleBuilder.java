package com.my365days.planner;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Places open tasks into free time. Pure logic with fixed rules: sleep, fixed commitments, recorded blocks, calendar events
 * and rest days are left alone; there is a daily limit and a break between sessions; whatever does not fit is reported.
 */
public final class ScheduleBuilder {
    public record Prefs(int dayStart, int dayEnd, int maxMinutes, int sessionMinutes, int breakMinutes, int restDays, String peak) {
        public static final Prefs DEFAULT = new Prefs(360, 1320, 180, 60, 10, 0, "MORNING");

        public boolean rests(LocalDate day) {
            return (restDays & DayService.bit(day)) != 0;
        }
    }

    public record Block(UUID id, int startMin, int endMin, String category, String activity, String status,
                        String actualNote, Integer actualMin, boolean locked, String source, UUID taskId) {
        private Block piece(int start, int end) {
            return new Block(UUID.randomUUID(), start, end, category, activity, null, null, null, false, source, null);
        }

        boolean fixed() {
            return locked || status != null || Category.isSleep(category) || taskId != null;
        }
    }

    /** busy holds calendar events and anything running over from the night before, as {start, end} minutes. */
    public record Day(LocalDate date, List<Block> blocks, List<int[]> busy) {}

    /** minutes is what still needs a place. waitingOn names an unfinished goal this task depends on, or is null. */
    public record Task(UUID id, String title, String category, int priority, LocalDate start, LocalDate due, int minutes, String waitingOn,
                       String preferred, List<UUID> after) {
        public Task(UUID id, String title, String category, int priority, LocalDate start, LocalDate due, int minutes, String waitingOn) {
            this(id, title, category, priority, start, due, minutes, waitingOn, null, List.of());
        }
    }

    public record Result(Map<LocalDate, List<Block>> changed, List<String> explanation, int placedMinutes, int unplacedMinutes) {}

    private static final int SMALLEST = 15, SHORTEST_SESSION = 30, SESSIONS_PER_DAY = 2;

    private ScheduleBuilder() {}

    /** @param from the first minute of the first day that may be used, so nothing is planned in the past */
    public static Result build(List<Day> days, List<Task> tasks, Prefs p, int from) {
        Map<LocalDate, List<Block>> after = new LinkedHashMap<>();
        Map<LocalDate, boolean[]> taken = new HashMap<>();
        Map<LocalDate, Integer> budget = new HashMap<>();
        for (int i = 0; i < days.size(); i++) {
            Day d = days.get(i);
            after.put(d.date(), new ArrayList<>(d.blocks()));
            boolean[] used = new boolean[1440];
            d.busy().forEach(b -> mark(used, b[0], b[1]));
            if (i == 0) mark(used, 0, from);
            // Keep the break around tasks that are already on the day.
            d.blocks().stream().filter(b -> b.taskId() != null).forEach(b -> mark(used, b.startMin() - p.breakMinutes(), b.endMin() + p.breakMinutes()));
            taken.put(d.date(), used);
            int already = d.blocks().stream().filter(b -> b.taskId() != null).mapToInt(b -> b.endMin() - b.startMin()).sum();
            budget.put(d.date(), p.rests(d.date()) ? 0 : p.maxMinutes() - already);
        }

        List<Task> ordered = new ArrayList<>(tasks);
        ordered.sort(Comparator.comparingInt(Task::priority).thenComparing(Task::due, Comparator.nullsLast(Comparator.naturalOrder())).thenComparing(Task::title));
        ordered = prerequisitesFirst(ordered);
        // Where each placed task ends, and which could not be finished, for the tasks that wait on them.
        Map<UUID, LocalDateTime> finished = new HashMap<>();
        Set<UUID> pending = new HashSet<>();
        ordered.forEach(t -> pending.add(t.id()));
        List<String> why = new ArrayList<>(), problems = new ArrayList<>();
        Set<LocalDate> touched = new LinkedHashSet<>();
        LocalDate first = days.isEmpty() ? null : days.get(0).date(), last = days.isEmpty() ? null : days.get(days.size() - 1).date();
        int placed = 0, unplaced = 0;

        for (Task t : ordered) {
            if (t.waitingOn() != null) {
                problems.add("'%s' waits until the goal '%s' is achieved.".formatted(t.title(), t.waitingOn()));
                continue;
            }
            LocalDateTime ready = null;
            boolean blocked = false;
            for (UUID before : t.after()) {
                if (finished.containsKey(before)) {
                    if (ready == null || finished.get(before).isAfter(ready)) ready = finished.get(before);
                } else if (pending.contains(before)) blocked = true;
            }
            if (blocked) {
                problems.add("'%s' waits for an earlier task that does not fit yet.".formatted(t.title()));
                continue;
            }
            if (t.start() != null && last != null && t.start().isAfter(last)) continue;
            boolean overdue = t.due() != null && first != null && t.due().isBefore(first);
            int left = Math.max(t.minutes(), SMALLEST), got = 0;
            List<String> slots = new ArrayList<>();
            for (var entry : after.entrySet()) {
                LocalDate day = entry.getKey();
                if (left < SMALLEST) break;
                if (t.start() != null && day.isBefore(t.start())) continue;
                if (ready != null && day.isBefore(ready.toLocalDate())) continue;
                if (!overdue && t.due() != null && day.isAfter(t.due())) break;
                for (int session = 0; session < SESSIONS_PER_DAY && left >= SMALLEST; session++) {
                    // Split evenly rather than leave a few minutes over for a sliver of a session.
                    int length = left > p.sessionMinutes() && left - p.sessionMinutes() < SHORTEST_SESSION ? (left + 1) / 2 : Math.min(left, p.sessionMinutes());
                    int want = Math.min(length, budget.get(day));
                    int least = Math.max(SMALLEST, Math.min(SHORTEST_SESSION, length));
                    if (want < least) break;
                    List<Block> blocks = entry.getValue();
                    boolean[] free = taken.get(day);
                    if (ready != null && day.equals(ready.toLocalDate())) {
                        free = free.clone();
                        mark(free, 0, ready.getHour() == 0 && ready.getMinute() == 0 ? 1440 : ready.getHour() * 60 + ready.getMinute());
                    }
                    int[] slot = find(blocks, free, p, t, want, least);
                    if (slot == null) break;
                    int start = slot[0], end = slot[1];
                    place(blocks, start, end, t);
                    mark(taken.get(day), start - p.breakMinutes(), end + p.breakMinutes());
                    budget.merge(day, -(end - start), Integer::sum);
                    left -= end - start;
                    got += end - start;
                    touched.add(day);
                    slots.add("%s %02d:%02d".formatted(day, start / 60, start % 60));
                }
            }
            placed += got;
            if (left < SMALLEST && !slots.isEmpty()) {
                pending.remove(t.id());
                for (var entry : after.entrySet())
                    for (Block b : entry.getValue())
                        if (t.id().equals(b.taskId())) {
                            LocalDateTime end = entry.getKey().atStartOfDay().plusMinutes(b.endMin() + p.breakMinutes());
                            if (!finished.containsKey(t.id()) || end.isAfter(finished.get(t.id()))) finished.put(t.id(), end);
                        }
            }
            if (got > 0) why.add("%s'%s': %d minutes (%s).".formatted(overdue ? "Overdue: " : "", t.title(), got, String.join(", ", slots)));
            if (left >= SMALLEST) {
                unplaced += left;
                problems.add("No room for %d minutes of '%s'%s.".formatted(left, t.title(), !overdue && t.due() != null && last != null && !t.due().isAfter(last) ? " before " + t.due() : " in this period"));
            }
        }
        if (unplaced > 0)
            problems.add("To fit more: plan further ahead, raise the daily limit (now %d minutes), free some time in your routine, or drop lower priority tasks. Sleep is not reduced.".formatted(p.maxMinutes()));
        if (tasks.isEmpty()) problems.add("There are no open tasks that still need time.");
        Map<LocalDate, List<Block>> changed = new LinkedHashMap<>();
        for (LocalDate day : after.keySet()) {
            if (!touched.contains(day)) continue;
            List<Block> list = after.get(day);
            list.sort(Comparator.comparingInt(Block::startMin));
            changed.put(day, list);
        }
        problems.addAll(why);
        return new Result(changed, problems, placed, unplaced);
    }

    /** Keeps the given order except that a task never comes before one it waits for. */
    private static List<Task> prerequisitesFirst(List<Task> tasks) {
        Map<UUID, Task> byId = new HashMap<>();
        tasks.forEach(t -> byId.put(t.id(), t));
        LinkedHashMap<UUID, Task> out = new LinkedHashMap<>();
        Set<UUID> seen = new HashSet<>();
        tasks.forEach(t -> visit(t, byId, seen, out));
        return new ArrayList<>(out.values());
    }

    private static void visit(Task t, Map<UUID, Task> byId, Set<UUID> seen, Map<UUID, Task> out) {
        if (!seen.add(t.id())) return;
        for (UUID before : t.after()) if (byId.containsKey(before)) visit(byId.get(before), byId, seen, out);
        out.put(t.id(), t);
    }

    /** Minutes that could take tasks on these days, within the daily limit. */
    public static int capacity(List<Day> days, Prefs p) {
        int total = 0;
        for (Day d : days) {
            if (p.rests(d.date())) continue;
            boolean[] used = new boolean[1440];
            d.busy().forEach(b -> mark(used, b[0], b[1]));
            int free = 0;
            for (int m = p.dayStart(); m < p.dayEnd(); m++) if (!used[m] && open(d.blocks(), m)) free++;
            int already = d.blocks().stream().filter(b -> b.taskId() != null).mapToInt(b -> b.endMin() - b.startMin()).sum();
            total += Math.max(0, Math.min(free, p.maxMinutes() - already));
        }
        return total;
    }

    /** A block set aside for this kind of work comes first, then open time, in the preferred part of the day for priority 1 and 2. */
    private static int[] find(List<Block> blocks, boolean[] used, Prefs p, Task t, int want, int least) {
        if (t.category() != null) {
            int[] own = run(used, p.dayStart(), p.dayEnd(), want, least, m -> blocks.stream().anyMatch(b -> covers(b, m) && !b.fixed() && b.category().equalsIgnoreCase(t.category()))
                    && blocks.stream().noneMatch(b -> covers(b, m) && b.fixed()));
            if (own != null) return own;
        }
        String when = t.preferred() != null ? t.preferred() : t.priority() <= 2 ? p.peak() : null;
        if (when != null) {
            int peakFrom = switch (when) { case "AFTERNOON" -> 720; case "EVENING" -> 1020; default -> 0; };
            int peakTo = switch (when) { case "AFTERNOON" -> 1020; case "EVENING" -> 1440; default -> 720; };
            int[] best = run(used, Math.max(p.dayStart(), peakFrom), Math.min(p.dayEnd(), peakTo), want, least, m -> open(blocks, m));
            if (best != null) return best;
        }
        return run(used, p.dayStart(), p.dayEnd(), want, least, m -> open(blocks, m));
    }

    private static boolean open(List<Block> blocks, int m) {
        return blocks.stream().allMatch(b -> !covers(b, m) || !b.fixed() && Category.isFlexible(b.category()));
    }

    private static boolean covers(Block b, int m) {
        return m >= b.startMin() && m < b.endMin();
    }

    /** First stretch of free minutes of the wanted length; failing that, the first long enough to be worth using. */
    private static int[] run(boolean[] used, int from, int to, int want, int least, java.util.function.IntPredicate free) {
        int[] shorter = null;
        int start = -1;
        for (int m = from; m <= to; m++) {
            boolean ok = m < to && !used[m] && free.test(m);
            if (ok && start < 0) start = m;
            if (start < 0) continue;
            if (ok && m - start + 1 == want) return new int[]{start, m + 1};
            if (!ok) {
                if (shorter == null && m - start >= least) shorter = new int[]{start, m};
                start = -1;
            }
        }
        return shorter;
    }

    /** Puts the task block in, splitting whatever flexible or matching block was there. */
    private static void place(List<Block> blocks, int start, int end, Task t) {
        String category = t.category() != null ? t.category() : "Planned task";
        for (Block b : List.copyOf(blocks)) {
            if (Math.min(end, b.endMin()) <= Math.max(start, b.startMin())) continue;
            if (!Category.isFlexible(b.category())) category = b.category();
            blocks.remove(b);
            if (b.startMin() < start) blocks.add(b.piece(b.startMin(), start));
            if (b.endMin() > end) blocks.add(b.piece(end, b.endMin()));
        }
        blocks.add(new Block(UUID.randomUUID(), start, end, category, t.title(), null, null, null, false, "PLANNER", t.id()));
    }

    private static void mark(boolean[] used, int from, int to) {
        for (int m = Math.max(0, from); m < Math.min(1440, to); m++) used[m] = true;
    }
}
