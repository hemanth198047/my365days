package com.my365days.workbook;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

/** Everything read from a workbook, before anything is saved. */
public class PlanData {
    public record Goal(String level, String title, String category, String description, String success, String constraint,
                       String actual, String rhythm, LocalDate start, LocalDate due) {}
    public record Track(String area, String priority, Double planned, Double actual) {}
    public record Day(LocalDate day, String weeklyFocus, String primary, String side, String family, String status,
                      Double sleepHours, Integer movementMin, Integer customerTalks, String notes, List<Track> tracks,
                      BigDecimal revenue, BigDecimal expense) {}
    public record Hour(LocalDate day, int startMin, int endMin, String category, String activity, String status, String note) {}
    public record Week(LocalDate start, String priority, String toFinish, String happened, String adjustment) {}
    public record RoutineBlock(int startMin, int endMin, String category, String activity) {}
    public record Routine(String name, String variant, List<RoutineBlock> blocks) {}
    public record Step(int startSecond, int endSecond, String routine, String own) {}
    public record Target(String stream, BigDecimal amount, List<BigDecimal> shares) {}

    public int year;
    public String name;
    public String timezone;
    public String profile;
    public String sideStream = "Side income";
    public Integer sleepStartMin;
    public Integer sleepEndMin;
    public Target target;
    public final List<Goal> goals = new ArrayList<>();
    public final List<Day> days = new ArrayList<>();
    public final List<Hour> hours = new ArrayList<>();
    public final List<Week> weeks = new ArrayList<>();
    public final List<Routine> routines = new ArrayList<>();
    public final List<Step> steps = new ArrayList<>();
    public final List<String> warnings = new ArrayList<>();
}
