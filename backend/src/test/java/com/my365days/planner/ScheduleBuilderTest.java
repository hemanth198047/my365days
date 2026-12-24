package com.my365days.planner;

import static org.junit.jupiter.api.Assertions.*;

import com.my365days.planner.ScheduleBuilder.*;
import java.time.LocalDate;
import java.util.*;
import org.junit.jupiter.api.Test;

class ScheduleBuilderTest {
    private static final LocalDate MONDAY = LocalDate.of(2027, 3, 1);
    private static final Prefs PREFS = new Prefs(360, 1320, 120, 60, 10, 1 << 6, "MORNING");

    private static Block block(int from, int to, String category) {
        return new Block(UUID.randomUUID(), from, to, category, category, null, null, null, false, "ROUTINE", null);
    }

    private static Day day(int offset, Block... blocks) {
        return new Day(MONDAY.plusDays(offset), List.of(blocks), List.of());
    }

    private static Task task(String title, int minutes, int priority, LocalDate due) {
        return new Task(UUID.randomUUID(), title, null, priority, null, due, minutes, null);
    }

    private static List<Block> placed(Result r, int offset) {
        return r.changed().getOrDefault(MONDAY.plusDays(offset), List.of()).stream().filter(b -> b.taskId() != null).toList();
    }

    @Test
    void usesOpenTimeOnlyAndLeavesSleepAndWorkAlone() {
        var sleep = block(0, 420, "Sleep");
        var work = block(540, 1020, "Official work");
        var result = ScheduleBuilder.build(List.of(day(0, sleep, work, block(1140, 1200, "Free time"), block(1200, 1320, "Family"))),
                List.of(task("Write", 60, 3, null)), PREFS, 0);
        var at = placed(result, 0).get(0);
        assertEquals(420, at.startMin());
        assertEquals(480, at.endMin());
        assertTrue(result.changed().get(MONDAY).containsAll(List.of(sleep, work)));
    }

    @Test
    void keepsTheDailyLimitTheBreakAndTheRestDay() {
        var days = new ArrayList<Day>();
        for (int i = 0; i < 7; i++) days.add(day(i));
        var result = ScheduleBuilder.build(days, List.of(task("Big", 900, 3, null)), PREFS, 0);
        for (int i = 0; i < 6; i++) {
            var list = placed(result, i);
            assertEquals(120, list.stream().mapToInt(b -> b.endMin() - b.startMin()).sum());
            assertTrue(list.get(1).startMin() - list.get(0).endMin() >= 10);
        }
        assertTrue(placed(result, 6).isEmpty(), "Sunday is a rest day");
        assertEquals(720, result.placedMinutes());
        assertEquals(180, result.unplacedMinutes());
    }

    @Test
    void doesNotScheduleAfterTheDueDateAndSaysSo() {
        var result = ScheduleBuilder.build(List.of(day(0), day(1), day(2)), List.of(task("Report", 300, 1, MONDAY.plusDays(1))), PREFS, 0);
        assertTrue(placed(result, 2).isEmpty());
        assertEquals(60, result.unplacedMinutes());
        assertTrue(result.explanation().get(0).contains("before " + MONDAY.plusDays(1)));
    }

    @Test
    void skipsCalendarEventsThePastAndFlexibleBlocksAlreadyHoldingATask() {
        var held = new Block(UUID.randomUUID(), 600, 660, "Free time", "Earlier task", null, null, null, false, "PLANNER", UUID.randomUUID());
        var day = new Day(MONDAY, List.of(held), List.of(new int[]{480, 600}));
        var result = ScheduleBuilder.build(List.of(day), List.of(task("Next", 60, 3, null)), PREFS, 480);
        assertEquals(670, placed(result, 0).stream().filter(b -> b.activity().equals("Next")).findFirst().orElseThrow().startMin());
    }

    @Test
    void fillsABlockSetAsideForTheSameCategory() {
        var t = new Task(UUID.randomUUID(), "Chapter 3", "Second income", 3, null, null, 60, null);
        var result = ScheduleBuilder.build(List.of(day(0, block(1140, 1200, "Second income"))), List.of(t), PREFS, 0);
        assertEquals(1140, placed(result, 0).get(0).startMin());
    }

    @Test
    void doesNotCutSlivers() {
        var result = ScheduleBuilder.build(List.of(day(0)), List.of(task("Draft", 80, 3, null)), PREFS, 0);
        assertEquals(List.of(40, 40), placed(result, 0).stream().map(b -> b.endMin() - b.startMin()).toList());
    }

    @Test
    void holdsBackTasksWhoseGoalIsWaiting() {
        var t = new Task(UUID.randomUUID(), "Launch", null, 1, null, null, 60, "Build");
        var result = ScheduleBuilder.build(List.of(day(0)), List.of(t), PREFS, 0);
        assertTrue(result.changed().isEmpty());
        assertTrue(result.explanation().get(0).contains("Build"));
    }
}
