package com.my365days.billing;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.my365days.core.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.*;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

/**
 * Buys a month or a year of a plan with a Razorpay payment link. Card and bank details are entered on Razorpay's page and
 * never reach this server. A plan changes only when a signed webhook confirms payment, never because of a redirect.
 */
@RestController
@RequestMapping("/api/billing")
public class PaymentController {
    public record Price(String plan, String period, long amount) {}
    public record Checkout(@NotBlank String plan, @NotBlank String period) {}

    private final Db db;
    private final Current current;
    private final ObjectMapper json;
    private final String keyId, keySecret, webhookSecret, currency, base, appUrl;
    private final List<Price> prices = new ArrayList<>();
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    PaymentController(Db db, Current current, ObjectMapper json, @Value("${payments.key-id}") String keyId,
                      @Value("${payments.key-secret}") String keySecret, @Value("${payments.webhook-secret}") String webhookSecret,
                      @Value("${payments.currency}") String currency, @Value("${payments.prices}") String prices,
                      @Value("${payments.base-url}") String base, @Value("${app-url}") String appUrl) {
        this.db = db;
        this.current = current;
        this.json = json;
        this.keyId = keyId.trim();
        this.keySecret = keySecret.trim();
        this.webhookSecret = webhookSecret.trim();
        this.currency = currency.trim();
        this.base = base;
        this.appUrl = appUrl.replaceAll("/+$", "");
        this.prices.addAll(parse(prices));
    }

    static List<Price> parse(String text) {
        List<Price> out = new ArrayList<>();
        for (String item : text.split(",")) {
            if (item.isBlank()) continue;
            String[] p = item.trim().split(":");
            if (p.length != 3 || !List.of("PREMIUM", "FAMILY", "BUSINESS").contains(p[0]) || !List.of("MONTH", "YEAR").contains(p[1]) || Long.parseLong(p[2]) < 100)
                throw new IllegalStateException("BILLING_PRICES entry not understood: " + item.trim());
            out.add(new Price(p[0], p[1], Long.parseLong(p[2])));
        }
        return out;
    }

    static boolean signed(String secret, byte[] body, String signature) {
        if (secret.isEmpty() || signature == null) return false;
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return MessageDigest.isEqual(HexFormat.of().formatHex(mac.doFinal(body)).getBytes(StandardCharsets.US_ASCII),
                    signature.getBytes(StandardCharsets.US_ASCII));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    private boolean configured() {
        return !keyId.isEmpty() && !keySecret.isEmpty() && !webhookSecret.isEmpty() && !prices.isEmpty();
    }

    @GetMapping
    public Map<String, Object> status() {
        return Map.of("configured", configured(), "currency", currency, "prices", configured() ? prices : List.of(),
                "history", db.rows("select plan, period, amount, currency, status, created_at, paid_at from payment where user_id = ? and status = 'PAID' order by created_at desc", current.user()));
    }

    @PostMapping("/checkout")
    public Map<String, String> checkout(@Valid @RequestBody Checkout c) {
        if (!configured()) throw ApiException.bad("Online payment is not set up on this server");
        Price price = prices.stream().filter(p -> p.plan().equals(c.plan()) && p.period().equals(c.period())).findFirst()
                .orElseThrow(() -> ApiException.bad("That plan is not on sale"));
        UUID user = current.user();
        var u = db.one("select email, display_name from app_user where id = ?", user);
        UUID id = UUID.randomUUID();
        db.update("insert into payment(id, user_id, plan, period, amount, currency) values (?,?,?,?,?,?)", id, user, price.plan(), price.period(), price.amount(), currency);
        try {
            var body = Map.of("amount", price.amount(), "currency", currency, "accept_partial", false, "reference_id", id.toString().replace("-", ""),
                    "description", "My365Days " + price.plan().toLowerCase(Locale.ROOT) + " for one " + price.period().toLowerCase(Locale.ROOT),
                    "customer", Map.of("name", u.get("displayName"), "email", u.get("email")),
                    "callback_url", appUrl + "/connect", "callback_method", "get");
            var request = HttpRequest.newBuilder(URI.create(base + "/v1/payment_links/")).timeout(Duration.ofSeconds(30))
                    .header("Authorization", "Basic " + Base64.getEncoder().encodeToString((keyId + ":" + keySecret).getBytes(StandardCharsets.UTF_8)))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofByteArray(json.writeValueAsBytes(body))).build();
            var response = http.send(request, HttpResponse.BodyHandlers.ofString());
            JsonNode out = json.readTree(response.body());
            String link = out.path("id").asText(""), url = out.path("short_url").asText("");
            if (response.statusCode() >= 300 || link.isEmpty() || url.isEmpty()) throw failed(id);
            db.update("update payment set link_id = ? where id = ?", link, id);
            return Map.of("url", url);
        } catch (IOException e) {
            throw failed(id);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw failed(id);
        }
    }

    private ApiException failed(UUID id) {
        db.update("update payment set status = 'FAILED' where id = ?", id);
        return new ApiException(HttpStatus.BAD_GATEWAY, "The payment page could not be created. You have not been charged.");
    }

    @PostMapping("/webhook")
    @Transactional
    public void webhook(@RequestBody byte[] body, @RequestHeader(value = "X-Razorpay-Signature", required = false) String signature) throws IOException {
        if (!signed(webhookSecret, body, signature)) throw new ApiException(HttpStatus.UNAUTHORIZED, "Bad signature");
        JsonNode event = json.readTree(body);
        if (!"payment_link.paid".equals(event.path("event").asText())) return;
        JsonNode link = event.at("/payload/payment_link/entity");
        var row = db.find("select id, user_id, plan, period, amount, currency from payment where link_id = ? and status = 'CREATED' for update", link.path("id").asText(""));
        // Already applied, or not one of ours: acknowledge so it is not sent again.
        if (row.isEmpty()) return;
        var p = row.get();
        if (link.path("amount_paid").asLong() < ((Number) p.get("amount")).longValue() || !p.get("currency").equals(link.path("currency").asText())) return;
        db.update("update payment set status = 'PAID', paid_at = now() where id = ?", p.get("id"));
        String length = "YEAR".equals(p.get("period")) ? "1 year" : "1 month";
        // Buying the same plan again adds to the time left. A different plan starts now.
        db.update("""
                update app_user set plan_until = (case when plan = ? and plan_until > now() then plan_until else now() end) + ?::interval,
                  plan = ? where id = ?""", p.get("plan"), length, p.get("plan"), p.get("userId"));
    }
}
