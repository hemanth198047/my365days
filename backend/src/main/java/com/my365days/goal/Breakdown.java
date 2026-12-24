package com.my365days.goal;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;

/** Splits a goal's period into calendar quarters and months and shares out each measure by the days in them. */
public final class Breakdown {
    public record Measure(String title, String unit, BigDecimal current, BigDecimal target) {}
    public record Step(String level, String title, LocalDate start, LocalDate due, String criteria, List<Step> steps) {}

    private Breakdown() {}

    public static List<Step> of(String title, LocalDate from, LocalDate to, List<Measure> measures) {
        List<Step> quarters = new ArrayList<>();
        for (LocalDate q = from; !q.isAfter(to); ) {
            LocalDate end = min(to, LocalDate.of(q.getYear(), (q.getMonthValue() - 1) / 3 * 3 + 1, 1).plusMonths(3).minusDays(1));
            List<Step> months = new ArrayList<>();
            for (LocalDate m = q; !m.isAfter(end); ) {
                LocalDate last = min(end, m.withDayOfMonth(m.lengthOfMonth()));
                months.add(new Step("MONTH", name(m.getMonth().name()) + " " + m.getYear() + ": " + title, m, last,
                        criteria(measures, from, to, last), List.of()));
                m = last.plusDays(1);
            }
            quarters.add(new Step("QUARTER", "Q" + ((q.getMonthValue() - 1) / 3 + 1) + " " + q.getYear() + ": " + title, q, end,
                    criteria(measures, from, to, end), months));
            q = end.plusDays(1);
        }
        return quarters;
    }

    /** Where each measure should stand by the end of the step, on a steady pace. */
    private static String criteria(List<Measure> measures, LocalDate from, LocalDate to, LocalDate by) {
        long total = ChronoUnit.DAYS.between(from, to) + 1, done = ChronoUnit.DAYS.between(from, by) + 1;
        StringJoiner out = new StringJoiner("; ");
        for (Measure m : measures) {
            BigDecimal value = m.current().add(m.target().subtract(m.current()).multiply(BigDecimal.valueOf(done))
                    .divide(BigDecimal.valueOf(total), 0, RoundingMode.HALF_UP));
            out.add(m.title() + " at " + value.stripTrailingZeros().toPlainString() + (m.unit() == null ? "" : " " + m.unit()));
        }
        return out.length() == 0 ? null : out.toString();
    }

    private static LocalDate min(LocalDate a, LocalDate b) {
        return a.isBefore(b) ? a : b;
    }

    private static String name(String month) {
        return month.charAt(0) + month.substring(1).toLowerCase(Locale.ROOT);
    }
}
