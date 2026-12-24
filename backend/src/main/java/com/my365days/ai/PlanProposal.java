package com.my365days.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.my365days.core.ApiException;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;
import org.springframework.http.HttpStatus;

/** A goal breakdown awaiting approval, whether it came from a model or from the built-in template. */
public record PlanProposal(String summary, List<String> assumptions, List<String> risks, List<Step> goals, List<Todo> tasks) {
    public record Step(String level, String title, String successCriteria, LocalDate startDate, LocalDate dueDate) {}
    public record Todo(String title, LocalDate startDate, LocalDate dueDate, Integer estimateMin) {}

    /** Working sessions for the next four weeks that add up to the weekly hours, at most eight a week and 32 in all. */
    public static List<Todo> sessions(String title, LocalDate from, LocalDate to, double hoursPerWeek) {
        int weekly = (int) Math.round(hoursPerWeek * 60);
        int count = Math.min(8, Math.max(1, (int) Math.ceil(weekly / 90.0)));
        int each = Math.max(15, Math.min(480, weekly / count / 5 * 5));
        String name = title.length() > 120 ? title.substring(0, 120) : title;
        List<Todo> out = new ArrayList<>();
        for (int week = 0; week < 4; week++) {
            LocalDate start = from.plusWeeks(week);
            if (start.isAfter(to)) break;
            for (int i = 1; i <= count; i++)
                out.add(new Todo("%s: week %d, session %d".formatted(name, week + 1, i), start, earlier(start.plusDays(6), to), each));
        }
        return out;
    }

    /** Model output is untrusted: reject anything outside the expected shape, dates or size. */
    public static PlanProposal parse(String reply, ObjectMapper json, LocalDate from, LocalDate to) {
        int a = reply.indexOf('{'), b = reply.lastIndexOf('}');
        if (a < 0 || b <= a) throw invalid();
        PlanProposal p;
        try {
            p = json.readValue(reply.substring(a, b + 1), PlanProposal.class);
        } catch (Exception e) {
            throw invalid();
        }
        if (p.goals() == null || p.goals().isEmpty() || p.goals().size() > 40 || p.tasks() == null || p.tasks().size() > 60) throw invalid();
        for (Step s : p.goals())
            if (s == null || !List.of("HALF_YEAR", "QUARTER", "MONTH", "WEEK").contains(s.level()) || bad(s.title(), 200)
                    || (s.successCriteria() != null && s.successCriteria().length() > 2000) || outside(s.startDate(), from, to)
                    || outside(s.dueDate(), from, to) || s.dueDate().isBefore(s.startDate()))
                throw invalid();
        for (Todo t : p.tasks())
            if (t == null || bad(t.title(), 200) || outside(t.dueDate(), from, to)
                    || (t.startDate() != null && (outside(t.startDate(), from, to) || t.startDate().isAfter(t.dueDate())))
                    || (t.estimateMin() != null && (t.estimateMin() < 5 || t.estimateMin() > 480)))
                throw invalid();
        return new PlanProposal(p.summary(), Objects.requireNonNullElse(p.assumptions(), List.of()),
                Objects.requireNonNullElse(p.risks(), List.of()), p.goals(), p.tasks());
    }

    /** Works without any AI service: splits the period evenly and asks the user to set each measure. */
    public static PlanProposal template(String title, LocalDate from, LocalDate to, double hoursPerWeek) {
        List<Step> steps = new ArrayList<>();
        long days = ChronoUnit.DAYS.between(from, to) + 1;
        String shortTitle = title.length() > 150 ? title.substring(0, 150) : title;
        if (days > 100)
            for (LocalDate s = from; !s.isAfter(to); s = s.plusMonths(3))
                steps.add(new Step("QUARTER", "Quarter from " + s + ": " + shortTitle, "Write the measurable result this quarter must show", s, earlier(s.plusMonths(3).minusDays(1), to)));
        int months = 0;
        for (LocalDate s = from; !s.isAfter(to) && months < 12; s = s.plusMonths(1), months++)
            steps.add(new Step("MONTH", "Month from " + s + ": " + shortTitle, "Name one deliverable you can show", s, earlier(s.plusMonths(1).minusDays(1), to)));
        for (LocalDate s = from; !s.isAfter(to) && s.isBefore(from.plusWeeks(4)); s = s.plusWeeks(1))
            steps.add(new Step("WEEK", "Week from " + s + ": " + shortTitle, "About %.1f hours planned".formatted(hoursPerWeek), s, earlier(s.plusDays(6), to)));
        List<Todo> tasks = new ArrayList<>();
        String[] first = {"Write what success looks like and how you will measure it", "List what you need: skills, money, people, approvals",
                "Name the biggest risk and one way to test it", "Block your first working sessions in the calendar", "Review progress and adjust next week"};
        for (int i = 0; i < first.length; i++)
            tasks.add(new Todo(first[i] + " (" + (shortTitle.length() > 60 ? shortTitle.substring(0, 60) : shortTitle) + ")",
                    from, earlier(from.plusDays(6), to), 45));
        tasks.addAll(sessions(title, from, to, hoursPerWeek));
        return new PlanProposal("Template breakdown: an even split of the period. Rename each step with a specific result.",
                List.of("About %.1f hours a week are available for this goal".formatted(hoursPerWeek)),
                List.of("A template cannot judge feasibility; check your workload on the Calendar page"), steps, tasks);
    }

    private static LocalDate earlier(LocalDate a, LocalDate b) {
        return a.isAfter(b) ? b : a;
    }

    private static boolean bad(String s, int max) {
        return s == null || s.isBlank() || s.length() > max;
    }

    private static boolean outside(LocalDate d, LocalDate from, LocalDate to) {
        return d == null || d.isBefore(from) || d.isAfter(to);
    }

    private static ApiException invalid() {
        return new ApiException(HttpStatus.BAD_GATEWAY, "The AI reply did not match the expected plan format. Nothing was saved. Try again.");
    }
}
