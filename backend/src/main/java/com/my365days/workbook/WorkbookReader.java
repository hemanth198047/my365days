package com.my365days.workbook;

import com.my365days.core.ApiException;
import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;
import java.util.regex.Pattern;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Component;

/**
 * Reads the planner workbook layout by header text. Cell contents are untrusted data: formulas are never evaluated,
 * and hourly formulas are recomputed from the Routines sheet instead of trusting cached results.
 */
@Component
public class WorkbookReader {
    private static final Pattern SLEEP = Pattern.compile("^\\s*(\\d{1,2}):(\\d{2})\\s*[–-]\\s*(\\d{1,2}):(\\d{2})");
    private static final int HEADER = 4; // spreadsheet row 5

    public PlanData read(byte[] file) {
        try (Workbook wb = new XSSFWorkbook(new ByteArrayInputStream(file))) {
            for (String required : List.of("Setup", "Daily Plan", "Routines"))
                if (wb.getSheet(required) == null) throw ApiException.bad("This is not a planner workbook: the '" + required + "' sheet is missing");
            PlanData out = new PlanData();
            setup(wb.getSheet("Setup"), out);
            routines(wb.getSheet("Routines"), out);
            days(wb.getSheet("Daily Plan"), out);
            goals(wb.getSheet("Year Goals"), out);
            weeks(wb.getSheet("Weekly Review"), out);
            steps(wb.getSheet("Focus Hour"), out);
            hours(wb, out);
            target(wb.getSheet("Dashboard"), out);
            return out;
        } catch (ApiException e) {
            throw e;
        } catch (Exception e) {
            throw ApiException.bad("The file could not be read as an .xlsx planner workbook");
        }
    }

    private void setup(Sheet s, PlanData out) {
        out.profile = text(s, 4, 2);
        Double year = number(s, 5, 2);
        if (year == null || year < 1900 || year > 2200) throw ApiException.bad("Setup has no valid year");
        out.year = year.intValue();
        out.name = text(s, 6, 2);
        String zone = text(s, 7, 2);
        if ("IST".equalsIgnoreCase(zone)) out.timezone = "Asia/Kolkata";
        else if (zone != null) out.warnings.add("Time zone '" + zone + "' was not recognised; your account time zone is kept.");
        String sleep = text(s, 9, 2);
        if (sleep != null) {
            var m = SLEEP.matcher(sleep);
            if (m.find()) {
                out.sleepStartMin = (Integer.parseInt(m.group(1)) % 24) * 60 + Integer.parseInt(m.group(2));
                out.sleepEndMin = (Integer.parseInt(m.group(3)) % 24) * 60 + Integer.parseInt(m.group(4));
            }
        }
    }

    private void routines(Sheet s, PlanData out) {
        for (int col = 2; ; col++) {
            String name = text(s, HEADER, col), variant = text(s, HEADER + 1, col);
            if (name == null || variant == null) break;
            List<PlanData.RoutineBlock> blocks = new ArrayList<>();
            for (int h = 0; h < 24; h++) {
                String v = text(s, HEADER + 2 + h, col);
                if (v == null) continue;
                int split = v.indexOf(": ");
                boolean labelled = split > 0 && split <= 28 && v.substring(0, split).chars().noneMatch(Character::isDigit);
                blocks.add(new PlanData.RoutineBlock(h * 60, (h + 1) * 60,
                        labelled ? v.substring(0, split) : category(v), labelled ? v.substring(split + 2) : v));
            }
            out.routines.add(new PlanData.Routine(name, variant, blocks));
        }
    }

    static String category(String activity) {
        String a = activity.toLowerCase(Locale.ROOT);
        if (a.startsWith("sleep")) return "Sleep";
        if (contains(a, "school", "revision", "study", "homework")) return "School / study";
        if (contains(a, "store", "shop", "customer", "stock", "sales", "reconcile")) return "Store";
        if (contains(a, "freshen", "walk", "sport", "outdoor", "hygiene", "wind")) return "Health";
        if (contains(a, "family", "dinner", "lunch", "breakfast", "household")) return "Family";
        return "Recreation";
    }

    private static boolean contains(String s, String... words) {
        return Arrays.stream(words).anyMatch(s::contains);
    }

    private void days(Sheet s, PlanData out) {
        Map<String, Integer> col = new LinkedHashMap<>();
        Row header = s.getRow(HEADER);
        if (header == null) throw ApiException.bad("Daily Plan has no header row");
        for (Cell c : header) {
            String t = text(s, HEADER, c.getColumnIndex());
            if (t != null) col.put(t, c.getColumnIndex());
        }
        Integer date = col.get("Date");
        if (date == null) throw ApiException.bad("Daily Plan has no Date column");

        // Main side-income stream: "Plan side hrs" or "Plan <name> hrs" in the eighth column.
        String planHeader = text(s, HEADER, 7);
        if (planHeader != null && planHeader.startsWith("Plan ") && !planHeader.equals("Plan side hrs"))
            out.sideStream = capital(planHeader.substring(5).replace(" hrs", ""));
        Map<String, int[]> extra = extraTracks(col);

        for (int r = HEADER + 1; r <= s.getLastRowNum(); r++) {
            LocalDate day = date(s, r, date);
            if (day == null) continue;
            if (day.getYear() != out.year) {
                out.warnings.add("Daily Plan row " + (r + 1) + " is outside " + out.year + " and was skipped.");
                continue;
            }
            List<PlanData.Track> tracks = new ArrayList<>();
            Double planned = number(s, r, 7), actual = number(s, r, 8);
            if (planned != null || actual != null) tracks.add(new PlanData.Track(out.sideStream, null, planned, actual));
            for (var e : extra.entrySet()) {
                String priority = text(s, r, e.getValue()[0]);
                Double p = number(s, r, e.getValue()[1]), a = number(s, r, e.getValue()[2]);
                if (priority != null || p != null || a != null) tracks.add(new PlanData.Track(e.getKey(), priority, p, a));
            }
            Double movement = number(s, r, col.get("Movement min")), talks = number(s, r, col.get("Customer talks"));
            out.days.add(new PlanData.Day(day, text(s, r, 3), text(s, r, 4), text(s, r, 5), text(s, r, 6),
                    status(text(s, r, col.get("Day status"))), number(s, r, col.get("Actual sleep hrs")),
                    movement == null ? null : movement.intValue(), talks == null ? null : talks.intValue(),
                    text(s, r, col.get("Notes / next action")), tracks, money(number(s, r, 12)), money(number(s, r, 13))));
        }
    }

    /** Pairs "<area> priority|focus" columns with their "Plan x hrs" and "Actual x hrs" columns. */
    private static Map<String, int[]> extraTracks(Map<String, Integer> col) {
        List<String> areas = col.entrySet().stream()
                .filter(e -> e.getValue() > 15 && (e.getKey().endsWith(" priority") || e.getKey().endsWith(" focus")))
                .map(Map.Entry::getKey).toList();
        List<String> keys = new ArrayList<>(col.entrySet().stream()
                .filter(e -> e.getValue() > 15 && e.getKey().startsWith("Plan ") && e.getKey().endsWith(" hrs"))
                .map(e -> e.getKey().substring(5, e.getKey().length() - 4)).toList());
        Map<String, String> matched = new HashMap<>();
        for (String area : areas)
            for (String key : keys)
                if (area.toLowerCase(Locale.ROOT).contains(key.toLowerCase(Locale.ROOT))) { matched.put(area, key); break; }
        keys.removeAll(matched.values());
        Map<String, int[]> out = new LinkedHashMap<>();
        for (String area : areas) {
            String key = matched.containsKey(area) ? matched.get(area) : keys.isEmpty() ? null : keys.remove(0);
            String name = area.replaceAll(" (priority|focus)$", "");
            out.put(name, new int[]{col.get(area), key == null ? -1 : col.getOrDefault("Plan " + key + " hrs", -1),
                    key == null ? -1 : col.getOrDefault("Actual " + key + " hrs", -1)});
        }
        return out;
    }

    private void goals(Sheet s, PlanData out) {
        if (s == null) return;
        int annual = -1, emptyAreas = 0;
        for (int r = HEADER + 1; r <= s.getLastRowNum(); r++) {
            String first = text(s, r, 1);
            if ("Area".equals(first)) { annual = r; continue; }
            String title = text(s, r, 2);
            if (first == null) continue;
            if (annual < 0) {
                int month = month(first);
                if (month == 0 || title == null) continue;
                LocalDate start = LocalDate.of(out.year, month, 1);
                out.goals.add(new PlanData.Goal("MONTH", title, null, text(s, r, 3), text(s, r, 4), text(s, r, 5),
                        text(s, r, 6), null, start, start.plusMonths(1).minusDays(1)));
            } else if (title == null) {
                emptyAreas++;
            } else {
                out.goals.add(new PlanData.Goal("YEAR", title, first, text(s, r, 3), text(s, r, 4), null, text(s, r, 6),
                        text(s, r, 5), LocalDate.of(out.year, 1, 1), LocalDate.of(out.year, 12, 31)));
            }
        }
        if (emptyAreas > 0) out.warnings.add(emptyAreas + " annual priority rows have no goal yet and were skipped.");
    }

    private static int month(String name) {
        for (var m : java.time.Month.values())
            if (m.name().equalsIgnoreCase(name)) return m.getValue();
        return 0;
    }

    private void weeks(Sheet s, PlanData out) {
        if (s == null) return;
        for (int r = HEADER + 1; r <= s.getLastRowNum(); r++) {
            LocalDate start = date(s, r, 1);
            if (start == null || start.getYear() != out.year) continue;
            var w = new PlanData.Week(start, text(s, r, 3), text(s, r, 4), text(s, r, 5), text(s, r, 9));
            if (w.priority() != null || w.toFinish() != null || w.happened() != null || w.adjustment() != null) out.weeks.add(w);
        }
    }

    private void steps(Sheet s, PlanData out) {
        if (s == null) return;
        for (int r = HEADER + 1; r <= s.getLastRowNum(); r++) {
            Double from = number(s, r, 1), to = number(s, r, 2);
            String routine = text(s, r, 3);
            if (from == null || to == null || routine == null || to <= from) continue;
            out.steps.add(new PlanData.Step((int) Math.round(from * 86400), (int) Math.round(to * 86400), routine, text(s, r, 4)));
        }
    }

    private void hours(Workbook wb, PlanData out) {
        int recomputed = 0, invalid = 0;
        for (Sheet s : wb) {
            String d = text(s, HEADER, 3);
            if (!"Date".equals(text(s, HEADER, 1)) || d == null || !d.startsWith("Start")) continue;
            for (int r = HEADER + 1; r <= s.getLastRowNum(); r++) {
                LocalDate day = date(s, r, 1);
                Double start = number(s, r, 3), end = number(s, r, 4);
                if (day == null) continue;
                if (start == null || end == null || day.getYear() != out.year) { invalid++; continue; }
                int from = (int) Math.round((start % 1) * 1440), to = (int) Math.round((end % 1) * 1440);
                if (to <= from) to += 1440;
                String category = text(s, r, 5), activity = text(s, r, 6);
                if (formula(s, r, 6)) {
                    var block = fromRoutine(out, day, from);
                    category = block == null ? null : block.category();
                    activity = block == null ? null : block.activity();
                    if (block != null) recomputed++;
                }
                String status = status(text(s, r, 7)), note = text(s, r, 8);
                if (activity == null && status == null && note == null) continue;
                out.hours.add(new PlanData.Hour(day, from, to, category == null ? "Other" : category,
                        activity == null ? "Unplanned" : activity, status, note));
            }
        }
        if (recomputed > 0) out.warnings.add(recomputed + " hourly formulas were recalculated from the Routines sheet.");
        if (invalid > 0) out.warnings.add(invalid + " hourly rows had an invalid date or time and were skipped.");
    }

    private static PlanData.RoutineBlock fromRoutine(PlanData out, LocalDate day, int startMin) {
        String variant = day.getDayOfWeek().getValue() > 5 ? "Weekend" : "Weekday";
        return out.routines.stream().filter(r -> r.name().equals(out.profile) && r.variant().equals(variant))
                .flatMap(r -> r.blocks().stream()).filter(b -> b.startMin() == startMin).findFirst().orElse(null);
    }

    private void target(Sheet s, PlanData out) {
        if (s == null) return;
        BigDecimal amount = null;
        List<BigDecimal> shares = new ArrayList<>();
        boolean table = false;
        for (int r = 0; r <= s.getLastRowNum(); r++) {
            String label = text(s, r, 1);
            if (label == null) continue;
            if (label.startsWith("Annual net target")) amount = money(number(s, r, 2));
            else if ("Target share".equals(text(s, r, 2))) table = true;
            else if (table && month(label) > 0) {
                Double share = number(s, r, 2);
                shares.add(share == null ? BigDecimal.ZERO : BigDecimal.valueOf(share));
            }
        }
        if (amount == null) return;
        double sum = shares.stream().mapToDouble(BigDecimal::doubleValue).sum();
        if (shares.size() == 12 && Math.abs(sum - 1) < 0.001) out.target = new PlanData.Target(out.sideStream, amount, shares);
        else out.warnings.add("The income target was skipped because its monthly shares do not add up to 100%.");
    }

    static String status(String s) {
        if (s == null) return null;
        return switch (s.trim().toLowerCase(Locale.ROOT)) {
            case "complete" -> "COMPLETE";
            case "partial" -> "PARTIAL";
            case "skipped" -> "SKIPPED";
            case "rescheduled" -> "RESCHEDULED";
            case "rest / leave" -> "REST";
            default -> null;
        };
    }

    private static String capital(String s) {
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    private static BigDecimal money(Double d) {
        return d == null || d < 0 ? null : BigDecimal.valueOf(d).setScale(2, RoundingMode.HALF_UP);
    }

    private static Cell cell(Sheet s, int r, Integer c) {
        if (c == null || c < 0) return null;
        Row row = s.getRow(r);
        return row == null ? null : row.getCell(c);
    }

    private static boolean formula(Sheet s, int r, int c) {
        Cell x = cell(s, r, c);
        return x != null && x.getCellType() == CellType.FORMULA;
    }

    private static String text(Sheet s, int r, Integer c) {
        Cell x = cell(s, r, c);
        if (x == null) return null;
        CellType t = x.getCellType() == CellType.FORMULA ? x.getCachedFormulaResultType() : x.getCellType();
        String v = t == CellType.STRING ? x.getStringCellValue().trim() : t == CellType.NUMERIC ? String.valueOf(x.getNumericCellValue()) : "";
        return v.isEmpty() ? null : v.length() > 4000 ? v.substring(0, 4000) : v;
    }

    private static Double number(Sheet s, int r, Integer c) {
        Cell x = cell(s, r, c);
        if (x == null) return null;
        CellType t = x.getCellType() == CellType.FORMULA ? x.getCachedFormulaResultType() : x.getCellType();
        return t == CellType.NUMERIC ? x.getNumericCellValue() : null;
    }

    private static LocalDate date(Sheet s, int r, int c) {
        Double n = number(s, r, c);
        return n == null || n < 1 ? null : DateUtil.getLocalDateTime(n).toLocalDate();
    }
}
