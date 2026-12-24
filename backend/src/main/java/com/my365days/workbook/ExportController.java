package com.my365days.workbook;

import com.my365days.core.*;
import com.my365days.review.WeekController;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/** Writes the planner in the same layout the importer reads. blank=true gives an empty reusable planner. */
@RestController
public class ExportController {
    private static final String[] MONTHS = {"Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"};

    private final Db db;
    private final Current current;

    ExportController(Db db, Current current) {
        this.db = db;
        this.current = current;
    }

    @GetMapping("/api/export/workbook")
    public ResponseEntity<byte[]> export(@RequestParam int year, @RequestParam(defaultValue = "false") boolean blank) throws IOException {
        if (year < 1900 || year > 2200) throw ApiException.bad("Year is out of range");
        UUID ws = current.workspace();
        try (var wb = new XSSFWorkbook(); var bytes = new ByteArrayOutputStream()) {
            new Writer(wb, ws, year, blank).write();
            wb.write(bytes);
            String name = (blank ? "Blank_" : "My_") + year + "_365_Day_Planner.xlsx";
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_TYPE, "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + name + "\"")
                    .body(bytes.toByteArray());
        }
    }

    private class Writer {
        final XSSFWorkbook wb;
        final UUID ws;
        final int year;
        final boolean blank;
        final CellStyle date, time, bold;
        final LocalDate from, to;

        Writer(XSSFWorkbook wb, UUID ws, int year, boolean blank) {
            this.wb = wb;
            this.ws = ws;
            this.year = year;
            this.blank = blank;
            from = LocalDate.of(year, 1, 1);
            to = LocalDate.of(year, 12, 31);
            date = style("yyyy-mm-dd");
            time = style("[h]:mm");
            bold = wb.createCellStyle();
            Font f = wb.createFont();
            f.setBold(true);
            bold.setFont(f);
        }

        CellStyle style(String format) {
            CellStyle s = wb.createCellStyle();
            s.setDataFormat(wb.createDataFormat().getFormat(format));
            return s;
        }

        /** Values start in column B. A String beginning with "=" is only treated as a formula via formula(). */
        Row row(Sheet s, int r, Object... values) {
            Row row = s.getRow(r) == null ? s.createRow(r) : s.getRow(r);
            for (int i = 0; i < values.length; i++) {
                Object v = values[i];
                if (v == null) continue;
                Cell c = row.createCell(i + 1);
                if (v instanceof LocalDate d) { c.setCellValue(d); c.setCellStyle(date); }
                else if (v instanceof Time t) { c.setCellValue(t.seconds() / 86400.0); c.setCellStyle(time); }
                else if (v instanceof Formula f) c.setCellFormula(f.text());
                else if (v instanceof Number n) c.setCellValue(n.doubleValue());
                // setCellValue(String) stores text, so user content can never become a formula.
                else c.setCellValue(v.toString());
            }
            return row;
        }

        Sheet sheet(String name, String title, Object... header) {
            Sheet s = wb.createSheet(name);
            row(s, 1, title);
            if (header.length > 0) {
                row(s, 4, header).forEach(c -> c.setCellStyle(bold));
                s.createFreezePane(0, 5);
            }
            for (int i = 1; i <= Math.max(header.length, 7); i++) s.setColumnWidth(i, 20 * 256);
            return s;
        }

        List<Map<String, Object>> query(String sql, Object... params) {
            return blank ? List.of() : db.rows(sql, params);
        }

        void write() {
            var targets = query("select stream, annual_amount, month_shares from financial_target where workspace_id = ? and year = ? order by stream limit 1", ws, year);
            var tracks = query("select * from daily_track where workspace_id = ? and day between ? and ?", ws, from, to);
            var money = query("select day, stream, type, sum(amount) as amount from financial_entry where workspace_id = ? and day between ? and ? group by 1,2,3", ws, from, to);
            String side = !targets.isEmpty() ? (String) targets.get(0).get("stream")
                    : !money.isEmpty() ? (String) money.get(0).get("stream") : "Side income";
            List<String> areas = tracks.stream().map(t -> (String) t.get("area")).filter(a -> !a.equals(side)).distinct().sorted().toList();
            String sideHeader = side.equals("Side income") ? "side" : side;

            dashboard(sideHeader, targets);
            setup();
            goals();
            daily(sideHeader, side, areas, tracks, money);
            weekly();
            routines();
            focus();
            months();
        }

        void dashboard(String side, List<Map<String, Object>> targets) {
            Sheet s = sheet("Dashboard", year + " dashboard");
            row(s, 5, "Days", "Months", "Planned hours", "Minutes", "Seconds", "Side hours planned", "Actual days logged");
            int days = java.time.Year.of(year).length();
            row(s, 6, days, 12, days * 24, days * 1440, days * 86400, new Formula("SUM('Daily Plan'!H6:H371)"),
                    new Formula("COUNTA('Daily Plan'!O6:O371)"));
            row(s, 9, "Month", "Days logged", "Plan " + side + " hrs", "Actual " + side + " hrs", "Revenue", "Expense", "Recorded net");
            for (int m = 1; m <= 12; m++) {
                String range = ",'Daily Plan'!$B$6:$B$371,\">=\"&DATE(" + year + "," + m + ",1),'Daily Plan'!$B$6:$B$371,\"<\"&DATE(" + year + "," + (m + 1) + ",1)";
                int r = 11 + m - 1;
                row(s, r - 1, java.time.Month.of(m).getDisplayName(java.time.format.TextStyle.FULL, Locale.ENGLISH),
                        new Formula("COUNTIFS('Daily Plan'!$O$6:$O$371,\"<>\"" + range + ")"),
                        new Formula("SUMIFS('Daily Plan'!$H$6:$H$371" + range + ")"),
                        new Formula("SUMIFS('Daily Plan'!$I$6:$I$371" + range + ")"),
                        new Formula("SUMIFS('Daily Plan'!$M$6:$M$371" + range + ")"),
                        new Formula("SUMIFS('Daily Plan'!$N$6:$N$371" + range + ")"),
                        new Formula("F" + r + "-G" + r));
            }
            row(s, 22, "Full year", new Formula("SUM(C11:C22)"), new Formula("SUM(D11:D22)"), new Formula("SUM(E11:E22)"),
                    new Formula("SUM(F11:F22)"), new Formula("SUM(G11:G22)"), new Formula("SUM(H11:H22)"));
            if (targets.isEmpty()) return;
            String[] shares = ((String) targets.get(0).get("monthShares")).split(",");
            row(s, 37, targets.get(0).get("stream") + " income target");
            row(s, 38, "Annual net target ₹", targets.get(0).get("annualAmount"));
            row(s, 39, "Month", "Target share", "Target net", "Recorded net", "Remaining");
            for (int m = 1; m <= 12; m++)
                row(s, 39 + m, java.time.Month.of(m).getDisplayName(java.time.format.TextStyle.FULL, Locale.ENGLISH),
                        Double.parseDouble(shares[m - 1]), new Formula("$C$39*C" + (40 + m)), new Formula("H" + (10 + m)),
                        new Formula("D" + (40 + m) + "-E" + (40 + m)));
        }

        void setup() {
            Sheet s = sheet("Setup", "Personal settings");
            var me = db.one("select u.display_name, u.timezone, p.sleep_start_min, p.sleep_end_min from app_user u join workspace w on w.owner_id = u.id join profile p on p.workspace_id = w.id and p.is_primary where w.id = ?", ws);
            var active = db.find("select name from routine where workspace_id = ? and active limit 1", ws);
            row(s, 4, "Planning profile", blank ? "Blank" : active.map(a -> a.get("name")).orElse("Blank"));
            row(s, 5, "Year", year);
            row(s, 6, "Name", blank ? null : me.get("displayName"));
            row(s, 7, "Timezone", "Asia/Kolkata".equals(me.get("timezone")) ? "IST" : me.get("timezone"));
            row(s, 9, "Sleep", blank ? null : clock((Integer) me.get("sleepStartMin")) + "–" + clock((Integer) me.get("sleepEndMin")));
        }

        void goals() {
            Sheet s = sheet("Year Goals", year + " goals", "Month", "Primary goal", "Key work", "Success evidence", "Constraint / decision gate", "Actual outcome");
            var goals = query("select * from goal where workspace_id = ? and start_date between ? and ? order by start_date, priority", ws, from, to);
            int r = 5;
            for (var g : goals)
                if ("MONTH".equals(g.get("level")))
                    row(s, r++, ((LocalDate) g.get("startDate")).getMonth().getDisplayName(java.time.format.TextStyle.FULL, Locale.ENGLISH),
                            g.get("title"), g.get("description"), g.get("successCriteria"), g.get("constraintNote"), g.get("actualOutcome"));
            r += 2;
            row(s, r++, "Area", "Annual goal", "Practical action", "Measure / target", "Review rhythm", "Actual");
            for (var g : goals)
                if ("YEAR".equals(g.get("level")))
                    row(s, r++, g.get("category") == null ? "General" : g.get("category"), g.get("title"), g.get("description"),
                            g.get("successCriteria"), g.get("reviewRhythm"), g.get("actualOutcome"));
        }

        void daily(String sideHeader, String side, List<String> areas, List<Map<String, Object>> tracks, List<Map<String, Object>> money) {
            List<Object> header = new ArrayList<>(List.of("Date", "Day", "Weekly focus", "Official / study / store priority",
                    "Second income / personal action", "Family / personal focus", "Plan " + sideHeader + " hrs", "Actual " + sideHeader + " hrs",
                    "Actual sleep hrs", "Movement min", "Customer talks", "Revenue ₹", "Expense ₹", "Day status", "Notes / next action"));
            // Same column order as the importer expects: all priorities, then planned hours, then actual hours.
            areas.forEach(a -> header.add(a + " focus"));
            areas.forEach(a -> header.add("Plan " + a + " hrs"));
            areas.forEach(a -> header.add("Actual " + a + " hrs"));
            Sheet s = sheet("Daily Plan", "Daily priorities and actuals", header.toArray());
            var plans = query("select * from daily_plan where workspace_id = ? and day between ? and ?", ws, from, to)
                    .stream().collect(Collectors.toMap(x -> x.get("day"), x -> x));
            Map<String, Map<String, Object>> track = tracks.stream().collect(Collectors.toMap(t -> t.get("day") + "|" + t.get("area"), t -> t));
            Map<String, Object> cash = money.stream().filter(m -> m.get("stream").equals(side))
                    .collect(Collectors.toMap(m -> m.get("day") + "|" + m.get("type"), m -> m.get("amount")));
            int r = 5;
            for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
                var p = plans.getOrDefault(d, Map.of());
                var t = track.getOrDefault(d + "|" + side, Map.of());
                List<Object> v = new ArrayList<>(Arrays.asList(d, d.getDayOfWeek().getDisplayName(java.time.format.TextStyle.SHORT, Locale.ENGLISH),
                        p.get("weeklyFocus"), p.get("primaryPriority"), p.get("sideAction"), p.get("familyFocus"), t.get("plannedHours"),
                        t.get("actualHours"), p.get("sleepHours"), p.get("movementMin"), p.get("customerTalks"),
                        cash.get(d + "|REVENUE"), cash.get(d + "|EXPENSE"), label((String) p.get("status")), p.get("notes")));
                for (String key : List.of("priorityText", "plannedHours", "actualHours"))
                    for (String a : areas) v.add(track.getOrDefault(d + "|" + a, Map.of()).get(key));
                row(s, r++, v.toArray());
            }
        }

        void weekly() {
            Sheet s = sheet("Weekly Review", "Weekly review and reset", "Week start", "Week end", "Priority", "What to finish",
                    "What actually happened", "Plan side hrs", "Actual side hrs", "Revenue ₹", "Next adjustment");
            var reviews = query("select * from weekly_review where workspace_id = ? and week_start between ? and ?", ws, from, to)
                    .stream().collect(Collectors.toMap(x -> x.get("weekStart"), x -> x));
            int r = 5;
            for (var w : WeekController.weeks(year)) {
                var x = reviews.getOrDefault(w.start(), Map.of());
                String range = ",'Daily Plan'!$B$6:$B$371,\">=\"&B" + (r + 1) + ",'Daily Plan'!$B$6:$B$371,\"<=\"&C" + (r + 1);
                row(s, r++, w.start(), w.end(), x.get("priority"), x.get("toFinish"), x.get("happened"),
                        new Formula("SUMIFS('Daily Plan'!$H$6:$H$371" + range + ")"), new Formula("SUMIFS('Daily Plan'!$I$6:$I$371" + range + ")"),
                        new Formula("SUMIFS('Daily Plan'!$M$6:$M$371" + range + ")"), x.get("adjustment"));
            }
        }

        void routines() {
            Sheet s = sheet("Routines", "Reusable weekly routine profiles");
            var routines = db.rows("select id, name, variant from routine where workspace_id = ? order by name, variant", ws);
            row(s, 5, "Hour");
            for (int h = 0; h < 24; h++) row(s, 6 + h, new Time(h * 3600));
            for (int i = 0; i < routines.size(); i++) {
                var x = routines.get(i);
                set(s, 4, i + 2, x.get("name").toString());
                set(s, 5, i + 2, x.get("variant").toString());
                for (var b : db.rows("select start_min, category, activity from routine_block where routine_id = ? order by start_min", x.get("id")))
                    set(s, 6 + (Integer) b.get("startMin") / 60, i + 2, b.get("category") + ": " + b.get("activity"));
                s.setColumnWidth(i + 2, 30 * 256);
            }
        }

        void set(Sheet s, int r, int c, String v) {
            (s.getRow(r) == null ? s.createRow(r) : s.getRow(r)).createCell(c).setCellValue(v);
        }

        void focus() {
            Sheet s = sheet("Focus Hour", "Minute-by-minute focus hour", "Start offset", "End offset", "Focus routine", "Your own action");
            int r = 5;
            for (var x : db.rows("select * from focus_step where workspace_id = ? order by start_second", ws))
                row(s, r++, new Time((Integer) x.get("startSecond")), new Time((Integer) x.get("endSecond")), x.get("routine"), blank ? null : x.get("ownAction"));
        }

        void months() {
            var stored = query("select day, start_min, end_min, category, activity, status, actual_note from time_block where workspace_id = ? and day between ? and ? order by day, start_min", ws, from, to)
                    .stream().collect(Collectors.groupingBy(x -> x.get("day")));
            var routine = query("select r.weekdays, b.start_min, b.end_min, b.category, b.activity from routine r join routine_block b on b.routine_id = r.id where r.workspace_id = ? and r.active order by b.start_min", ws);
            for (int m = 1; m <= 12; m++) {
                Sheet s = sheet(MONTHS[m - 1], MONTHS[m - 1] + " " + year + " hourly plan", "Date", "Day", "Start", "End", "Category", "Planned activity", "Status", "Actual / notes");
                int r = 5;
                for (LocalDate d = LocalDate.of(year, m, 1); d.getMonthValue() == m; d = d.plusDays(1)) {
                    int bit = 1 << (d.getDayOfWeek().getValue() - 1);
                    var blocks = stored.containsKey(d) ? stored.get(d)
                            : routine.stream().filter(b -> ((Integer) b.get("weekdays") & bit) != 0).toList();
                    if (blocks.isEmpty())
                        for (int h = 0; h < 24; h++) blocks = append(blocks, Map.of("startMin", h * 60, "endMin", (h + 1) * 60));
                    for (var b : blocks)
                        row(s, r++, d, d.getDayOfWeek().getDisplayName(java.time.format.TextStyle.SHORT, Locale.ENGLISH),
                                new Time((Integer) b.get("startMin") * 60), new Time((Integer) b.get("endMin") * 60),
                                b.get("category"), b.get("activity"), label((String) b.get("status")), b.get("actualNote"));
                }
            }
        }

        private List<Map<String, Object>> append(List<Map<String, Object>> list, Map<String, Object> item) {
            var copy = new ArrayList<>(list);
            copy.add(item);
            return copy;
        }
    }

    private record Time(int seconds) {}
    private record Formula(String text) {}

    private static String clock(int min) {
        return "%02d:%02d".formatted(min / 60, min % 60);
    }

    private static String label(String status) {
        if (status == null) return null;
        return status.equals("REST") ? "Rest / leave" : status.charAt(0) + status.substring(1).toLowerCase(Locale.ROOT).replace('_', ' ');
    }
}
