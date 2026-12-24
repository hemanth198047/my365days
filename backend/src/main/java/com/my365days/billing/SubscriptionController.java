package com.my365days.billing;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.my365days.core.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;

/**
 * Renewing plans through Razorpay Subscriptions, cancelling them, and receipts. The plan ids are created in the Razorpay dashboard.
 * As with one-off payments, only the signed webhook changes what an account may do.
 */
@RestController
@RequestMapping("/api/billing")
public class SubscriptionController {
    public record Subscribe(@NotBlank String plan, @NotBlank String period) {}

    private final Db db;
    private final Current current;
    private final ObjectMapper json;
    private final String keyId, keySecret, base, plans;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    SubscriptionController(Db db, Current current, ObjectMapper json, @Value("${payments.key-id}") String keyId,
                           @Value("${payments.key-secret}") String keySecret, @Value("${payments.base-url}") String base,
                           @Value("${payments.subscription-plans:}") String plans) {
        this.db = db;
        this.current = current;
        this.json = json;
        this.keyId = keyId.trim();
        this.keySecret = keySecret.trim();
        this.base = base;
        this.plans = plans.trim();
    }

    /** PLAN:PERIOD:razorpay_plan_id, comma separated. */
    private Map<String, String> offered() {
        Map<String, String> out = new LinkedHashMap<>();
        if (keyId.isEmpty() || keySecret.isEmpty()) return out;
        for (String item : plans.split(",")) {
            String[] p = item.trim().split(":");
            if (p.length == 3 && List.of("PREMIUM", "FAMILY", "BUSINESS").contains(p[0]) && List.of("MONTH", "YEAR").contains(p[1])) out.put(p[0] + ":" + p[1], p[2]);
        }
        return out;
    }

    @GetMapping("/subscription")
    public Map<String, Object> status() {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("offered", offered().keySet());
        out.put("active", db.rows("select id, plan, period, status, ends_at_cycle from subscription where user_id = ? and status in ('active','authenticated','pending','halted') order by created_at desc", current.user()));
        out.put("receipts", db.rows("select id, plan, period, status, paid_at from payment where user_id = ? and status in ('PAID','REFUNDED') order by paid_at desc", current.user()));
        return out;
    }

    @PostMapping("/subscribe")
    public Map<String, String> subscribe(@Valid @RequestBody Subscribe s) {
        String planId = offered().get(s.plan() + ":" + s.period());
        if (planId == null) throw ApiException.bad("That plan cannot be subscribed to on this server");
        UUID user = current.user();
        if (db.find("select 1 from subscription where user_id = ? and status in ('active','authenticated') and not ends_at_cycle", user).isPresent())
            throw ApiException.bad("Cancel your current subscription first");
        JsonNode out = call("/v1/subscriptions", Map.of("plan_id", planId, "total_count", s.period().equals("YEAR") ? 10 : 60, "customer_notify", 1));
        String id = out.path("id").asText(""), url = out.path("short_url").asText("");
        if (id.isEmpty() || url.isEmpty()) throw new ApiException(HttpStatus.BAD_GATEWAY, "The subscription page could not be created");
        db.update("insert into subscription(id, user_id, plan, period) values (?,?,?,?)", id, user, s.plan(), s.period());
        return Map.of("url", url);
    }

    /** Stops renewal. What is already paid for stays until the period ends. This is also how to move to a cheaper plan. */
    @PostMapping("/subscription/{id}/cancel")
    public void cancel(@PathVariable String id) {
        db.one("select 1 as x from subscription where id = ? and user_id = ?", id, current.user());
        if (!id.matches("[A-Za-z0-9_]+")) throw ApiException.bad("Unknown subscription");
        call("/v1/subscriptions/" + id + "/cancel", Map.of("cancel_at_cycle_end", 1));
        db.update("update subscription set ends_at_cycle = true where id = ?", id);
    }

    /** Before an account is removed: without this the payment service would go on charging with nothing left here to stop it. */
    public void cancelAll(UUID user) {
        for (var s : db.rows("select id from subscription where user_id = ? and status not in ('cancelled','completed','expired')", user)) {
            String id = (String) s.get("id");
            if (!id.matches("[A-Za-z0-9_]+")) continue;
            try {
                call("/v1/subscriptions/" + id + "/cancel", Map.of("cancel_at_cycle_end", 0));
            } catch (ApiException e) {
                throw new ApiException(HttpStatus.BAD_GATEWAY, "Your subscription could not be cancelled, so the account was not deleted. Try again later.");
            }
            db.update("update subscription set status = 'cancelled' where id = ?", id);
        }
    }

    /** A plain receipt for a payment. It is not a tax invoice. */
    @GetMapping(value = "/receipts/{id}", produces = MediaType.TEXT_PLAIN_VALUE)
    public String receipt(@PathVariable UUID id) {
        var p = db.one("""
                select p.id, p.plan, p.period, p.amount, p.currency, p.status, p.paid_at, p.provider_payment_id, u.display_name, u.email
                from payment p join app_user u on u.id = p.user_id where p.id = ? and p.user_id = ? and p.status in ('PAID','REFUNDED')""", id, current.user());
        return "My365Days receipt (not a tax invoice)\n\nReceipt: " + p.get("id") + "\nDate: " + p.get("paidAt") + "\nName: " + p.get("displayName")
                + "\nEmail: " + p.get("email") + "\nPlan: " + p.get("plan") + " for one " + p.get("period").toString().toLowerCase(Locale.ROOT)
                + "\nAmount: " + java.math.BigDecimal.valueOf(((Number) p.get("amount")).longValue(), 2) + " " + p.get("currency")
                + "\nStatus: " + p.get("status") + "\nPayment reference: " + Objects.toString(p.get("providerPaymentId"), "-") + "\n";
    }

    private JsonNode call(String path, Object body) {
        try {
            var request = HttpRequest.newBuilder(URI.create(base + path)).timeout(Duration.ofSeconds(30))
                    .header("Authorization", "Basic " + Base64.getEncoder().encodeToString((keyId + ":" + keySecret).getBytes(StandardCharsets.UTF_8)))
                    .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofByteArray(json.writeValueAsBytes(body))).build();
            var response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 300) throw new ApiException(HttpStatus.BAD_GATEWAY, "The payment service refused the request");
            return json.readTree(response.body());
        } catch (IOException e) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "The payment service could not be reached");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ApiException(HttpStatus.BAD_GATEWAY, "The request was interrupted");
        }
    }
}
