package com.my365days.planner;

import java.util.Arrays;
import java.util.Locale;

/** Classifies a block's free-text category. A heuristic: mixed blocks such as "Lunch / self-learning" count half. */
public final class Category {
    private static final String[] WORK = {"official", "second income", "software", "learn", "study", "school", "shop", "store", "business", "work", "planned task"};
    private static final String[] NOT_WORK = {"lunch", "meal", "dinner"};
    private static final String[] FLEXIBLE = {"buffer", "leisure", "recreation", "unallocated", "free"};

    private Category() {}

    public static boolean isSleep(String category) {
        return lower(category).startsWith("sleep");
    }

    public static int workMinutes(String category, int duration) {
        String c = lower(category);
        if (!has(c, WORK) || c.startsWith("travel")) return 0;
        return has(c, NOT_WORK) ? duration / 2 : duration;
    }

    /** Time that replanning may use for displaced work. Commute buffers are not free time. */
    public static boolean isFlexible(String category) {
        String c = lower(category);
        return has(c, FLEXIBLE) && !c.startsWith("travel");
    }

    private static boolean has(String c, String[] words) {
        return Arrays.stream(words).anyMatch(c::contains);
    }

    private static String lower(String s) {
        return s == null ? "" : s.toLowerCase(Locale.ROOT);
    }
}
