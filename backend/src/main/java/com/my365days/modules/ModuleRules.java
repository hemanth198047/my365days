package com.my365days.modules;

import com.my365days.core.ApiException;
import com.my365days.modules.ModuleTypes.Field;
import com.my365days.modules.ModuleTypes.Type;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.*;

/** Pure rules: field validation, spaced repetition and streaks. */
public final class ModuleRules {
    private ModuleRules() {}

    /** Returns only declared fields, checked. The "parent" reference is validated by the caller. */
    public static Map<String, Object> clean(Type type, Map<String, Object> in) {
        Map<String, Object> out = new LinkedHashMap<>();
        for (Field f : type.fields()) {
            if (f.kind() == ModuleTypes.Kind.REF) continue;
            Object v = in.get(f.name());
            if (v == null || v.toString().isBlank()) {
                if (f.required()) throw ApiException.bad(f.label() + " is required");
                continue;
            }
            String s = v.toString().trim();
            try {
                switch (f.kind()) {
                    case NUMBER -> {
                        double n = Double.parseDouble(s);
                        if (!(n >= f.min() && n <= f.max())) throw ApiException.bad(f.label() + " is out of range");
                        out.put(f.name(), n);
                        continue;
                    }
                    case DATE -> LocalDate.parse(s);
                    case TIME -> LocalTime.parse(s);
                    case CHOICE -> {
                        if (!f.options().contains(s)) throw ApiException.bad(f.label() + " has an unknown value");
                    }
                    default -> {
                        if (s.length() > (f.kind() == ModuleTypes.Kind.LONG ? 10_000 : 300)) throw ApiException.bad(f.label() + " is too long");
                    }
                }
            } catch (ApiException e) {
                throw e;
            } catch (RuntimeException e) {
                throw ApiException.bad(f.label() + " is not valid");
            }
            out.put(f.name(), s);
        }
        return out;
    }

    /** Simple spaced repetition: a remembered topic doubles its gap, a forgotten one starts again tomorrow. */
    public static int nextInterval(int current, boolean remembered) {
        return remembered ? Math.min(365, Math.max(1, current) * 2) : 1;
    }

    /** Consecutive days ticked, counting back from today, or from yesterday if today is not ticked yet. */
    public static int streak(Set<LocalDate> done, LocalDate today) {
        LocalDate d = done.contains(today) ? today : today.minusDays(1);
        int n = 0;
        while (done.contains(d)) {
            n++;
            d = d.minusDays(1);
        }
        return n;
    }
}
