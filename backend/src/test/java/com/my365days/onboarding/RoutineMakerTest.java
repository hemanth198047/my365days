package com.my365days.onboarding;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class RoutineMakerTest {
    private static int minutes(java.util.List<RoutineMaker.Block> day, String category) {
        return day.stream().filter(b -> b.category().equals(category)).mapToInt(b -> b.endMin() - b.startMin()).sum();
    }

    private static void coversTheDayOnce(java.util.List<RoutineMaker.Block> day) {
        int at = 0;
        for (var b : day) {
            assertEquals(at, b.startMin());
            at = b.endMin();
        }
        assertEquals(1440, at);
    }

    @Test
    void anOfficeDayKeepsSleepWorkAndOpenTime() {
        var day = RoutineMaker.day(new RoutineMaker.Shape(360, 1350, 540, 1080, 45, 30, 60, false), true);
        coversTheDayOnce(day);
        assertEquals(450, minutes(day, "Sleep"));
        assertEquals(480, minutes(day, "Official work"), "nine hours less lunch");
        assertTrue(minutes(day, "Free time") > 0);
    }

    @Test
    void aNightShiftAndSleepAfterMidnightNeverOverlap() {
        var day = RoutineMaker.day(new RoutineMaker.Shape(840, 420, 1320, 360, 30, 0, 30, false), true);
        coversTheDayOnce(day);
        assertEquals(420, minutes(day, "Sleep"));
        assertEquals(420, minutes(day, "Official work"));
    }
}
