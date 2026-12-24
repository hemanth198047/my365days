package com.my365days.modules;

import java.util.*;

/** The record types of the student, work, business, learning and wellness areas. */
public final class ModuleTypes {
    public enum Kind { TEXT, LONG, NUMBER, DATE, TIME, CHOICE, REF }

    /** For CHOICE, options are the allowed values. For REF, the single option is the referenced type. */
    public record Field(String name, String label, Kind kind, boolean required, List<String> options, Double min, Double max) {}

    /** dayField names the date used for ordering; check marks types that are ticked off day by day. */
    public record Type(String id, String area, String label, List<Field> fields, String dayField, boolean check) {}

    public static final Map<String, Type> ALL = new LinkedHashMap<>();

    static {
        String s = "student", w = "work", b = "business", l = "learning", h = "wellness";
        add("subject", s, "Subjects", null, false, req("name", "Subject", Kind.TEXT), f("teacher", "Teacher", Kind.TEXT), num("targetMark", "Target %", 0, 100));
        add("chapter", s, "Chapters", null, false, ref("subject"), req("name", "Chapter", Kind.TEXT), choice("state", "State", "Not started", "Studying", "Done"));
        add("class_slot", s, "Timetable", null, false, choice("weekday", "Day", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"), req("start", "From", Kind.TIME), f("end", "To", Kind.TIME), req("name", "Class", Kind.TEXT));
        add("homework", s, "Homework", "due", false, ref("subject"), req("name", "Homework", Kind.TEXT), req("due", "Due", Kind.DATE), choice("state", "State", "Open", "Done"));
        add("exam", s, "Exams", "date", false, ref("subject"), req("name", "Exam", Kind.TEXT), req("date", "Date", Kind.DATE), f("syllabus", "Syllabus", Kind.LONG));
        add("revision", s, "Spaced revision", "nextDue", false, ref("subject"), req("name", "Topic", Kind.TEXT), req("nextDue", "Next revision", Kind.DATE), num("interval", "Days between", 1, 365));
        add("mark", s, "Marks and mock tests", "date", false, ref("subject"), req("name", "Test", Kind.TEXT), req("date", "Date", Kind.DATE), choice("kind", "Kind", "Test", "Mock", "Exam"), num("score", "Score", 0, 10000, true), num("outOf", "Out of", 1, 10000, true), f("mistakes", "Mistakes to fix", Kind.LONG));

        add("flashcard", s, "Flashcards (active recall)", "nextDue", false, ref("subject"), req("name", "Question", Kind.TEXT), req("answer", "Answer", Kind.LONG), req("nextDue", "Next test", Kind.DATE), num("interval", "Days between", 1, 365));
        add("study_session", s, "Study sessions", "date", false, ref("subject"), req("date", "Date", Kind.DATE), req("name", "What you studied", Kind.TEXT), num("minutes", "Minutes", 1, 1440, true), num("focus", "Focus 1-5", 1, 5));
        add("activity", s, "Sports, recreation and activities", null, false, req("name", "Activity", Kind.TEXT), choice("kind", "Kind", "Sport", "Art or music", "Club", "Play"), num("hoursPerWeek", "Hours a week", 0, 60));
        add("work_item", w, "Work items", "due", false, req("name", "Item", Kind.TEXT), f("due", "Due", Kind.DATE), choice("state", "State", "Open", "Waiting", "Done"), f("note", "Note", Kind.LONG));
        add("meeting", w, "Meetings and follow-ups", "date", false, req("name", "Meeting", Kind.TEXT), req("date", "Date", Kind.DATE), f("actions", "Actions", Kind.LONG));
        add("achievement", w, "Achievements", "date", false, req("name", "Achievement", Kind.TEXT), req("date", "Date", Kind.DATE), f("impact", "Impact", Kind.LONG));

        add("idea", b, "Ideas", null, false, req("name", "Idea", Kind.TEXT), f("problem", "Problem it solves", Kind.LONG), num("pain", "Pain 1-5", 1, 5), num("reach", "Reach 1-5", 1, 5), num("effort", "Effort 1-5", 1, 5));
        add("validation", b, "Validation experiments", "date", false, ref("idea"), req("name", "Experiment", Kind.TEXT), req("date", "Date", Kind.DATE), f("expected", "Success means", Kind.TEXT), choice("result", "Result", "Running", "Passed", "Failed"), f("learned", "Learned", Kind.LONG));
        add("product", b, "Products", "launch", false, req("name", "Product", Kind.TEXT), choice("stage", "Stage", "Building", "Beta", "Launched", "Paused"), f("launch", "Launch date", Kind.DATE), f("next", "Next release", Kind.TEXT));
        add("customer", b, "Recurring customers", "since", false, ref("product"), req("name", "Customer", Kind.TEXT), num("monthlyFee", "Monthly fee", 0, 1e9, true), req("since", "Since", Kind.DATE), f("ended", "Ended", Kind.DATE));
        add("lead", b, "Leads", "date", false, req("name", "Lead", Kind.TEXT), req("date", "Date", Kind.DATE), choice("stage", "Stage", "New", "Talking", "Offer", "Won", "Lost"), f("note", "Note", Kind.TEXT));
        add("business", b, "Businesses", null, false, req("name", "Business", Kind.TEXT), f("note", "Note", Kind.LONG));
        add("checklist", b, "Operations checklist", null, true, ref("business"), req("name", "Daily check", Kind.TEXT));
        add("supplier", b, "Suppliers", null, false, ref("business"), req("name", "Supplier", Kind.TEXT), f("contact", "Contact", Kind.TEXT), f("followUp", "Follow up on", Kind.DATE));

        add("course", l, "Courses and certifications", "target", false, req("name", "Course", Kind.TEXT), f("skill", "Skill", Kind.TEXT), num("progress", "Progress %", 0, 100), f("target", "Finish by", Kind.DATE), f("certificate", "Certificate", Kind.TEXT));
        add("book", l, "Books", null, false, req("name", "Title", Kind.TEXT), num("pages", "Pages", 1, 100000), num("read", "Pages read", 0, 100000));
        add("skill", l, "Skills", null, false, req("name", "Skill", Kind.TEXT), num("level", "Level 1-5", 1, 5), num("target", "Target 1-5", 1, 5));
        add("study_log", l, "Learning log", "date", false, req("date", "Date", Kind.DATE), req("name", "What", Kind.TEXT), num("minutes", "Minutes", 1, 1440, true));

        add("habit", h, "Habits", null, true, req("name", "Habit", Kind.TEXT));
        add("health_log", h, "Health log", "date", false, req("date", "Date", Kind.DATE), num("sleepHours", "Sleep hours", 0, 24), num("activeMin", "Active minutes", 0, 1440), num("water", "Glasses of water", 0, 50), num("mood", "Mood 1-5", 1, 5), num("energy", "Energy 1-5", 1, 5));
        add("journal", h, "Private journal", "date", false, req("date", "Date", Kind.DATE), req("name", "Title", Kind.TEXT), f("text", "Entry", Kind.LONG));
    }

    private static void add(String id, String area, String label, String dayField, boolean check, Field... fields) {
        ALL.put(id, new Type(id, area, label, List.of(fields), dayField, check));
    }

    private static Field f(String name, String label, Kind kind) {
        return new Field(name, label, kind, false, null, null, null);
    }

    private static Field req(String name, String label, Kind kind) {
        return new Field(name, label, kind, true, null, null, null);
    }

    private static Field num(String name, String label, double min, double max) {
        return num(name, label, min, max, false);
    }

    private static Field num(String name, String label, double min, double max, boolean required) {
        return new Field(name, label, Kind.NUMBER, required, null, min, max);
    }

    private static Field choice(String name, String label, String... options) {
        return new Field(name, label, Kind.CHOICE, true, List.of(options), null, null);
    }

    private static Field ref(String type) {
        return new Field("parent", type.substring(0, 1).toUpperCase() + type.substring(1), Kind.REF, false, List.of(type), null, null);
    }
}
