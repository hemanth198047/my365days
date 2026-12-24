package com.my365days.goal;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;

/**
 * Compares recorded progress with a steady pace between the start and due dates. It is arithmetic, not a probability, and
 * says what it assumed.
 */
public record Forecast(String state, Integer expected, LocalDate projectedFinish, List<String> notes) {
    public static Forecast of(String status, int progress, LocalDate start, LocalDate due, LocalDate today, List<String> waitingOn, int openHighRisks) {
        List<String> notes = new ArrayList<>();
        waitingOn.forEach(g -> notes.add("Waits for the goal '" + g + "', which is not achieved."));
        if (openHighRisks > 0) notes.add(openHighRisks + " open high risk(s) are not reflected in the pace.");
        if ("ACHIEVED".equals(status) || progress >= 100) return new Forecast("DONE", null, null, notes);
        if ("CANCELLED".equals(status) || "POSTPONED".equals(status)) return new Forecast("PAUSED", null, null, notes);
        if (start == null || due == null) {
            notes.add("Add a start and a due date to compare progress with time.");
            return new Forecast("NO_DATES", null, null, notes);
        }
        if (today.isBefore(start)) return new Forecast("NOT_STARTED", 0, null, notes);
        long total = ChronoUnit.DAYS.between(start, due) + 1, spent = ChronoUnit.DAYS.between(start, today);
        int expected = (int) Math.min(100, Math.round(100.0 * spent / total));
        LocalDate finish = null;
        if (progress > 0 && spent > 0) {
            long more = (long) Math.ceil((100.0 - progress) * spent / progress);
            if (more <= 36_500) {
                finish = today.plusDays(more);
                notes.add("Assumes you keep the average pace since " + start + ": " + progress + "% in " + spent + " days.");
            }
        }
        notes.add("A steady pace would be at " + expected + "% today. You recorded " + progress + "%.");
        if (today.isAfter(due)) return new Forecast("OVERDUE", expected, finish, notes);
        // The first tenth of the period says too little to judge.
        if (spent * 10 < total) return new Forecast("TOO_EARLY", expected, null, notes);
        int behind = expected - progress;
        return new Forecast(behind <= 10 ? "ON_TRACK" : behind <= 25 ? "AT_RISK" : "OFF_TRACK", expected, finish, notes);
    }
}
