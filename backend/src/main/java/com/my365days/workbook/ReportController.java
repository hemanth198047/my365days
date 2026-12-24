package com.my365days.workbook;

import com.my365days.core.*;
import com.my365days.planner.DayService;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.util.*;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/** Printable planners for a day, week or month, and yearly reports. Text is always written as text, never as a formula. */
@RestController
@RequestMapping("/api/export")
public class ReportController {
    private final Db db;
    private final Current current;
    private final DayService days;

    ReportController(Db db, Current current, DayService days) {
        this.db = db;
        this.current = current;
        this.days = days;
    }

    @GetMapping("/planner")
    public ResponseEntity<byte[]> planner(@RequestParam String period, @RequestParam LocalDate from,
                                          @RequestParam(defaultValue = "false") boolean blank) throws IOException {
        if (from.getYear() < 1900 || from.getYear() > 2200) throw ApiException.bad("Date is out of range");
        LocalDate start = switch (period) {
            case "day" -> from;
            case "week" -> from.minusDays(from.getDayOfWeek().getValue() - 1);
            case "month" -> from.withDayOfMonth(1);
            default -> throw ApiException.bad("Choose day, week or month");
        };
        LocalDate end = period.equals("day") ? start : period.equals("week") ? start.plusDays(6) : start.plusMonths(1).minusDays(1);
        UUID ws = current.workspace();
        try (var book = new XSSFWorkbook()) {
            var sheet = new Table(book, "Planner", "Date", "Day", "Start", "End", "Category", "Activity", "Done", "Notes");
            for (LocalDate d = start; !d.isAfter(end); d = d.plusDays(1)) {
                var blocks = blank ? List.<Map<String, Object>>of() : days.blocks(ws, d);
                String name = d.getDayOfWeek().getDisplayName(java.time.format.TextStyle.SHORT, Locale.ENGLISH);
                if (blocks.isEmpty())
                    for (int h = 6; h < 23; h++) sheet.add(d, name, clock(h * 60), clock(h * 60 + 60));
                for (var b : blocks)
                    sheet.add(d, name, clock((Integer) b.get("startMin")), clock((Integer) b.get("endMin")), b.get("category"), b.get("activity"),
                            b.get("status"), b.get("actualNote"));
            }
            sheet.printable();
            return file(book, (blank ? "Blank_" : "My_") + period + "_planner_" + start + ".xlsx");
        }
    }

    @GetMapping("/report")
    public ResponseEntity<byte[]> report(@RequestParam String kind, @RequestParam int year) throws IOException {
        if (year < 1900 || year > 2200) throw ApiException.bad("Year is out of range");
        UUID ws = current.workspace();
        LocalDate from = LocalDate.of(year, 1, 1), to = LocalDate.of(year, 12, 31);
        try (var book = new XSSFWorkbook()) {
            switch (kind) {
                case "finance" -> {
                    var byMonth = new Table(book, "By month", "Month", "Income stream", "Revenue", "Expense", "Tax", "Net before tax");
                    for (var r : db.rows("""
                            select to_char(day, 'YYYY-MM') as month, stream,
                              coalesce(sum(amount) filter (where type='REVENUE'),0) as revenue, coalesce(sum(amount) filter (where type='EXPENSE'),0) as expense,
                              coalesce(sum(amount) filter (where type='TAX'),0) as tax
                            from financial_entry where workspace_id = ? and day between ? and ? group by 1,2 order by 1,2""", ws, from, to))
                        byMonth.add(r.get("month"), r.get("stream"), r.get("revenue"), r.get("expense"), r.get("tax"),
                                ((java.math.BigDecimal) r.get("revenue")).subtract((java.math.BigDecimal) r.get("expense")));
                    var entries = new Table(book, "Entries", "Date", "Income stream", "Type", "Amount", "Note");
                    for (var r : db.rows("select day, stream, type, amount, note from financial_entry where workspace_id = ? and day between ? and ? order by day", ws, from, to))
                        entries.add(r.get("day"), r.get("stream"), r.get("type"), r.get("amount"), r.get("note"));
                }
                case "productivity" -> {
                    var daily = new Table(book, "Days", "Date", "Blocks planned", "Recorded", "Completed", "Partial", "Skipped");
                    for (var r : db.rows("""
                            select day, count(*)::int as planned, count(status)::int as recorded,
                              count(*) filter (where status='COMPLETE')::int as complete, count(*) filter (where status='PARTIAL')::int as partial,
                              count(*) filter (where status='SKIPPED')::int as skipped
                            from time_block where workspace_id = ? and day between ? and ? group by day order by day""", ws, from, to))
                        daily.add(r.get("day"), r.get("planned"), r.get("recorded"), r.get("complete"), r.get("partial"), r.get("skipped"));
                    var goals = new Table(book, "Goals", "Goal", "Level", "Status", "Progress %", "Due");
                    for (var r : db.rows("select title, level, status, progress, due_date from goal where workspace_id = ? and (due_date is null or due_date between ? and ?) order by due_date", ws, from, to))
                        goals.add(r.get("title"), r.get("level"), r.get("status"), r.get("progress"), r.get("dueDate"));
                }
                case "family" -> {
                    var plan = new Table(book, "Family planner", "Date", "From", "To", "Kind", "What", "Who", "Done");
                    for (var r : db.rows("""
                            select i.day, i.start_min, i.end_min, i.kind, i.title, m.display_name as who, i.done from family_item i
                            join family_member me on me.family_id = i.family_id and me.workspace_id = ?
                            left join family_member m on m.id = i.assignee
                            where i.day is null or i.day between ? and ? order by i.day nulls last, i.start_min""", ws, from, to))
                        plan.add(r.get("day"), r.get("startMin") == null ? null : clock((Integer) r.get("startMin")),
                                r.get("endMin") == null ? null : clock((Integer) r.get("endMin")), r.get("kind"), r.get("title"), r.get("who"),
                                Boolean.TRUE.equals(r.get("done")) ? "Yes" : "");
                    plan.printable();
                }
                default -> throw ApiException.bad("Choose finance, productivity or family");
            }
            return file(book, year + "_" + kind + "_report.xlsx");
        }
    }

    private static final class Table {
        private final Sheet sheet;
        private final CellStyle date;
        private int next = 1;

        Table(XSSFWorkbook book, String name, String... header) {
            sheet = book.createSheet(name);
            date = book.createCellStyle();
            date.setDataFormat(book.createDataFormat().getFormat("yyyy-mm-dd"));
            Font font = book.createFont();
            font.setBold(true);
            CellStyle bold = book.createCellStyle();
            bold.setFont(font);
            Row row = sheet.createRow(0);
            for (int i = 0; i < header.length; i++) {
                Cell c = row.createCell(i);
                c.setCellValue(header[i]);
                c.setCellStyle(bold);
                sheet.setColumnWidth(i, 18 * 256);
            }
            sheet.createFreezePane(0, 1);
        }

        void add(Object... values) {
            Row row = sheet.createRow(next++);
            for (int i = 0; i < values.length; i++) {
                Object v = values[i];
                if (v == null) continue;
                Cell c = row.createCell(i);
                if (v instanceof LocalDate d) {
                    c.setCellValue(d);
                    c.setCellStyle(date);
                } else if (v instanceof Number n) c.setCellValue(n.doubleValue());
                else c.setCellValue(v.toString());
            }
        }

        void printable() {
            sheet.setFitToPage(true);
            sheet.getPrintSetup().setLandscape(true);
            sheet.getPrintSetup().setFitWidth((short) 1);
            sheet.getPrintSetup().setFitHeight((short) 0);
            sheet.setRepeatingRows(org.apache.poi.ss.util.CellRangeAddress.valueOf("1:1"));
        }
    }

    private static String clock(int min) {
        return "%02d:%02d".formatted(min / 60 % 24, min % 60);
    }

    private static ResponseEntity<byte[]> file(XSSFWorkbook book, String name) throws IOException {
        var bytes = new ByteArrayOutputStream();
        book.write(bytes);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_TYPE, "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + name + "\"")
                .body(bytes.toByteArray());
    }
}
