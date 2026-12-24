package com.my365days.finance;

import com.my365days.core.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;
import org.springframework.web.bind.annotation.*;

/** Month by month money in and out, and what the year could end at under stated assumptions. */
@RestController
@RequestMapping("/api/finance")
public class CashFlowController {
    private final Db db;
    private final Current current;

    CashFlowController(Db db, Current current) {
        this.db = db;
        this.current = current;
    }

    @GetMapping("/cashflow")
    public Map<String, Object> cashflow(@RequestParam int year, @RequestParam(required = false) String stream) {
        if (year < 1970 || year > 2200) throw ApiException.bad("Unknown year");
        UUID ws = current.workspace();
        var rows = db.rows("""
                select extract(month from day)::int as month,
                  coalesce(sum(amount) filter (where type = 'REVENUE'), 0) as revenue,
                  coalesce(sum(amount) filter (where type = 'EXPENSE'), 0) as expense,
                  coalesce(sum(amount) filter (where type = 'TAX'), 0) as tax
                from financial_entry where workspace_id = ? and day between ? and ? and (?::text is null or stream = ?)
                group by 1 order by 1""", ws, LocalDate.of(year, 1, 1), LocalDate.of(year, 12, 31), stream, stream);
        BigDecimal[] net = new BigDecimal[13];
        Arrays.fill(net, BigDecimal.ZERO);
        BigDecimal running = BigDecimal.ZERO;
        List<Map<String, Object>> months = new ArrayList<>();
        for (int m = 1; m <= 12; m++) {
            int month = m;
            var row = rows.stream().filter(r -> (Integer) r.get("month") == month).findFirst();
            BigDecimal revenue = row.map(r -> (BigDecimal) r.get("revenue")).orElse(BigDecimal.ZERO);
            BigDecimal expense = row.map(r -> (BigDecimal) r.get("expense")).orElse(BigDecimal.ZERO);
            BigDecimal tax = row.map(r -> (BigDecimal) r.get("tax")).orElse(BigDecimal.ZERO);
            net[m] = revenue.subtract(expense);
            running = running.add(net[m]).subtract(tax);
            months.add(Map.of("month", m, "revenue", revenue, "expense", expense, "tax", tax, "net", net[m], "cumulativeCash", running));
        }
        LocalDate today = LocalDate.now(ZoneId.of((String) db.one("select timezone from app_user where id = ?", current.user()).get("timezone")));
        List<Map<String, Object>> scenarios = new ArrayList<>();
        // Only whole months that have passed say anything about pace.
        int done = year < today.getYear() ? 12 : year > today.getYear() ? 0 : today.getMonthValue() - 1;
        if (done > 0 && done < 12) {
            BigDecimal so = BigDecimal.ZERO, recent = BigDecimal.ZERO;
            for (int m = 1; m <= done; m++) so = so.add(net[m]);
            int window = Math.min(3, done);
            for (int m = done - window + 1; m <= done; m++) recent = recent.add(net[m]);
            BigDecimal average = recent.divide(BigDecimal.valueOf(window), 2, RoundingMode.HALF_UP);
            for (var s : List.of(Map.entry("If it falls by a third", "0.667"), Map.entry("If the recent pace holds", "1"), Map.entry("If it grows by a third", "1.333")))
                scenarios.add(Map.of("label", s.getKey(), "yearNet", so.add(average.multiply(new BigDecimal(s.getValue())).multiply(BigDecimal.valueOf(12 - done))).setScale(2, RoundingMode.HALF_UP)));
        }
        return Map.of("months", months, "scenarios", scenarios,
                "assumption", "Recorded net of completed months, plus the average of the last three months for each month left. Not a forecast or a promise.");
    }
}
