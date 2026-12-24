package com.my365days.onboarding;

import java.util.*;

/** Turns a few facts about a day into a weekday or weekend routine. Sleep is placed first and nothing overwrites it. */
public final class RoutineMaker {
    public record Shape(int wake, int bed, Integer workStart, Integer workEnd, int commute, int exercise, int family, boolean student) {}
    public record Block(int startMin, int endMin, String category, String activity) {}

    private RoutineMaker() {}

    public static int sleepMinutes(int wake, int bed) {
        return Math.floorMod(wake - bed, 1440);
    }

    public static List<Block> day(Shape s, boolean working) {
        String[][] minutes = new String[1440][];
        paint(minutes, s.bed(), sleepMinutes(s.wake(), s.bed()), "Sleep", "Sleep");
        if (working && s.workStart() != null) {
            int length = Math.floorMod(s.workEnd() - s.workStart(), 1440);
            String category = s.student() ? "School" : "Official work";
            // Lunch first, so work fills the time around it.
            if (length >= 360) paint(minutes, s.workStart() + length / 2 - 30, 60, "Meal / recovery", "Lunch and a short break");
            paint(minutes, s.workStart(), length, category, s.student() ? "School" : "Work");
            paint(minutes, s.workStart() - s.commute(), s.commute(), "Travel / buffer", s.student() ? "Travel to school" : "Commute");
            paint(minutes, s.workEnd(), s.commute(), "Travel / buffer", "Return journey");
        }
        paint(minutes, s.wake(), 30, "Health / hygiene", "Get ready");
        paint(minutes, s.wake() + 30, s.exercise(), "Health / hygiene", "Exercise or a walk");
        paint(minutes, s.wake() + 30 + s.exercise(), 30, "Meal / recovery", "Breakfast");
        if (!working || s.workStart() == null) paint(minutes, 13 * 60, 60, "Meal / recovery", "Lunch");
        paint(minutes, s.bed() - 30, 30, "Health / hygiene", "Wind down, screens away");
        paint(minutes, 20 * 60, 45, "Meal / recovery", "Dinner");
        paint(minutes, 20 * 60 + 45, s.family(), "Family / personal", "Family time");

        List<Block> out = new ArrayList<>();
        for (int m = 0, start = 0; m < 1440; m++) {
            String[] here = minutes[m] == null ? new String[]{"Free time", "Open time for goals, errands or rest"} : minutes[m];
            minutes[m] = here;
            if (m > 0 && !Arrays.equals(here, minutes[m - 1])) {
                out.add(new Block(start, m, minutes[m - 1][0], minutes[m - 1][1]));
                start = m;
            }
            if (m == 1439) out.add(new Block(start, 1440, here[0], here[1]));
        }
        return out;
    }

    private static void paint(String[][] minutes, int from, int length, String category, String activity) {
        for (int i = 0; i < length; i++) {
            int m = Math.floorMod(from + i, 1440);
            if (minutes[m] == null) minutes[m] = new String[]{category, activity};
        }
    }
}
