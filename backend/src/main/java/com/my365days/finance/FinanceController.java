package com.my365days.finance;

import com.my365days.core.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;
import org.springframework.web.bind.annotation.*;

/** Income streams are kept separate: a target only counts entries from its own stream. */
@RestController
@RequestMapping("/api/finance")
public class FinanceController {
    public enum Type { REVENUE, EXPENSE, TAX }

    public record Entry(@NotNull LocalDate day, @NotBlank @Size(max = 80) String stream, @NotNull Type type,
                        @NotNull @DecimalMin("0") @Digits(integer = 12, fraction = 2) BigDecimal amount,
                        @Size(max = 500) String note, UUID goalId, @Pattern(regexp = "^$|[A-Z]{3}") String currency,
                        @DecimalMin(value = "0", inclusive = false) @Digits(integer = 10, fraction = 8) BigDecimal rate) {}
    public record Target(@NotBlank @Size(max = 80) String stream, @NotNull @DecimalMin("0") BigDecimal annualAmount,
                         @NotNull @Size(min = 12, max = 12) List<@NotNull @DecimalMin("0") @DecimalMax("1") BigDecimal> shares) {}

    private final Db db;
    private final Current current;

    FinanceController(Db db, Current current) {
        this.db = db;
        this.current = current;
    }

    @GetMapping("/entries")
    public List<Map<String, Object>> entries(@RequestParam int year) {
        return db.rows("""
                select id, day, stream, type, amount, note, source, currency, original_amount, rate from financial_entry
                where workspace_id = ? and day between ? and ? order by day desc, stream limit 1000""",
                current.workspace(), LocalDate.of(year, 1, 1), LocalDate.of(year, 12, 31));
    }

    @PostMapping("/entries")
    public Map<String, Object> add(@Valid @RequestBody Entry e) {
        if (e.goalId() != null) db.one("select 1 from goal where id = ? and workspace_id = ?", e.goalId(), current.workspace());
        boolean foreign = e.currency() != null && !e.currency().isEmpty();
        if (foreign && e.rate() == null) throw ApiException.bad("Give the exchange rate to your own currency");
        UUID id = UUID.randomUUID();
        db.update("insert into financial_entry(id, workspace_id, day, stream, type, amount, note, goal_id, currency, original_amount, rate) values (?,?,?,?,?,?,?,?,?,?,?)",
                id, current.workspace(), e.day(), e.stream().trim(), e.type(), foreign ? e.amount().multiply(e.rate()).setScale(2, java.math.RoundingMode.HALF_UP) : e.amount(),
                e.note(), e.goalId(), foreign ? e.currency() : null, foreign ? e.amount() : null, foreign ? e.rate() : null);
        return Map.of("id", id);
    }

    @DeleteMapping("/entries/{id}")
    public void delete(@PathVariable UUID id) {
        db.require(db.update("delete from financial_entry where id = ? and workspace_id = ?", id, current.workspace()));
    }

    @PutMapping("/targets/{year}")
    public void target(@PathVariable int year, @Valid @RequestBody Target t) {
        BigDecimal sum = t.shares().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        if (sum.subtract(BigDecimal.ONE).abs().compareTo(new BigDecimal("0.001")) > 0)
            throw ApiException.bad("Monthly shares must add up to 100%");
        db.update("""
                insert into financial_target(workspace_id, year, stream, annual_amount, month_shares) values (?,?,?,?,?)
                on conflict (workspace_id, year, stream) do update set annual_amount=excluded.annual_amount, month_shares=excluded.month_shares""",
                current.workspace(), year, t.stream().trim(), t.annualAmount(),
                String.join(",", t.shares().stream().map(BigDecimal::toPlainString).toList()));
    }

    @GetMapping("/targets/{year}")
    public List<Map<String, Object>> report(@PathVariable int year) {
        UUID ws = current.workspace();
        LocalDate today = LocalDate.now(ZoneId.of((String) db.one("select timezone from app_user where id = ?", current.user()).get("timezone")));
        return db.rows("select stream, annual_amount, month_shares from financial_target where workspace_id = ? and year = ? order by stream", ws, year)
                .stream().map(t -> {
                    BigDecimal annual = (BigDecimal) t.get("annualAmount");
                    String[] shares = ((String) t.get("monthShares")).split(",");
                    BigDecimal[] net = new BigDecimal[12];
                    Arrays.fill(net, BigDecimal.ZERO);
                    db.rows("""
                            select extract(month from day)::int as month,
                                   sum(case type when 'REVENUE' then amount when 'EXPENSE' then -amount else 0 end) as net
                            from financial_entry where workspace_id = ? and stream = ? and day between ? and ? group by 1""",
                            ws, t.get("stream"), LocalDate.of(year, 1, 1), LocalDate.of(year, 12, 31))
                            .forEach(r -> net[(Integer) r.get("month") - 1] = (BigDecimal) r.get("net"));
                    List<Map<String, Object>> months = new ArrayList<>();
                    BigDecimal cumTarget = BigDecimal.ZERO, cumNet = BigDecimal.ZERO;
                    for (int m = 0; m < 12; m++) {
                        BigDecimal target = annual.multiply(new BigDecimal(shares[m])).setScale(2, RoundingMode.HALF_UP);
                        cumTarget = cumTarget.add(target);
                        cumNet = cumNet.add(net[m]);
                        months.add(Map.of("month", m + 1, "share", new BigDecimal(shares[m]), "target", target, "net", net[m],
                                "remaining", target.subtract(net[m]), "cumulativeTarget", cumTarget, "cumulativeNet", cumNet));
                    }
                    int monthsLeft = today.getYear() < year ? 12 : today.getYear() > year ? 0 : 13 - today.getMonthValue();
                    BigDecimal remaining = annual.subtract(cumNet).max(BigDecimal.ZERO);
                    Map<String, Object> out = new LinkedHashMap<>();
                    out.put("stream", t.get("stream"));
                    out.put("annualAmount", annual);
                    out.put("recordedNet", cumNet);
                    out.put("remaining", remaining);
                    out.put("percent", annual.signum() == 0 ? BigDecimal.ZERO : cumNet.multiply(BigDecimal.valueOf(100)).divide(annual, 1, RoundingMode.HALF_UP));
                    out.put("requiredPerMonth", monthsLeft == 0 ? null : remaining.divide(BigDecimal.valueOf(monthsLeft), 2, RoundingMode.HALF_UP));
                    out.put("months", months);
                    return out;
                }).toList();
    }
}
