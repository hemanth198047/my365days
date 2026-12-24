package com.my365days.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/** Payments against a local stand-in for Razorpay. Nothing here shows that the real service behaves the same way. */
class PaymentTest extends ApiTest {
    private static final String WEBHOOK_SECRET = "test-webhook-secret";
    private static final List<String> CALLS = new CopyOnWriteArrayList<>();
    private static volatile boolean down;
    private static HttpServer razorpay;

    @DynamicPropertySource
    static void razorpay(DynamicPropertyRegistry registry) throws IOException {
        razorpay = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        razorpay.createContext("/", exchange -> {
            String path = exchange.getRequestURI().getPath();
            CALLS.add(path + " " + new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            String id = (path.contains("subscriptions") ? "sub_" : "plink_") + UUID.randomUUID().toString().replace("-", "").substring(0, 14);
            byte[] out = ("{\"id\":\"" + id + "\",\"short_url\":\"https://rzp.example/" + id + "\"}").getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(down ? 500 : 200, out.length);
            exchange.getResponseBody().write(out);
            exchange.close();
        });
        razorpay.start();
        registry.add("payments.base-url", () -> "http://127.0.0.1:" + razorpay.getAddress().getPort());
        registry.add("payments.key-id", () -> "test-key");
        registry.add("payments.key-secret", () -> "test-secret");
        registry.add("payments.webhook-secret", () -> WEBHOOK_SECRET);
        registry.add("payments.prices", () -> "PREMIUM:MONTH:19900");
        registry.add("payments.subscription-plans", () -> "PREMIUM:MONTH:plan_test");
    }

    private int webhook(String body, String secret) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            String signature = HexFormat.of().formatHex(mac.doFinal(body.getBytes(StandardCharsets.UTF_8)));
            return raw("POST", "/api/billing/webhook", body, null, Map.of("X-Razorpay-Signature", signature)).status();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private String checkout(User u) {
        return ok(u, "POST", "/api/billing/checkout", Map.of("plan", "PREMIUM", "period", "MONTH")).get("url").asText()
                .replace("https://rzp.example/", "");
    }

    private String subscribe(User u) {
        return ok(u, "POST", "/api/billing/subscribe", Map.of("plan", "PREMIUM", "period", "MONTH")).get("url").asText()
                .replace("https://rzp.example/", "");
    }

    private static String paid(String link, int amount, String payment) {
        return "{\"event\":\"payment_link.paid\",\"payload\":{\"payment_link\":{\"entity\":{\"id\":\"" + link + "\",\"amount_paid\":" + amount
                + ",\"currency\":\"INR\"}},\"payment\":{\"entity\":{\"id\":\"" + payment + "\"}}}}";
    }

    private static String charged(String sub, String payment, long end) {
        return "{\"event\":\"subscription.charged\",\"payload\":{\"subscription\":{\"entity\":{\"id\":\"" + sub + "\",\"status\":\"active\",\"current_end\":" + end
                + "}},\"payment\":{\"entity\":{\"id\":\"" + payment + "\",\"amount\":19900,\"currency\":\"INR\"}}}}";
    }

    private int receipts(User u) {
        return ok(u, "GET", "/api/billing/subscription", null).get("receipts").size();
    }

    @Test
    void onlyASignedFullPaymentChangesThePlanAndOnlyOnce() {
        User u = register();
        String link = checkout(u), pay = "pay_" + UUID.randomUUID();
        assertEquals(401, webhook(paid(link, 19900, pay), "not-the-secret"));
        assertEquals(200, webhook(paid(link, 100, pay), WEBHOOK_SECRET));
        assertEquals("FREE", ok(u, "GET", "/api/plan", null).get("plan").asText());
        assertEquals(200, webhook(paid(link, 19900, pay), WEBHOOK_SECRET));
        var first = ok(u, "GET", "/api/plan", null);
        assertEquals("PREMIUM", first.get("plan").asText());
        assertEquals(200, webhook(paid(link, 19900, pay), WEBHOOK_SECRET));
        assertEquals(first, ok(u, "GET", "/api/plan", null));
        assertEquals(1, receipts(u));
    }

    @Test
    void aFullRefundTakesTheTimeBackAndReceiptsArePrivate() {
        User u = register(), other = register();
        String link = checkout(u), pay = "pay_" + UUID.randomUUID();
        webhook(paid(link, 19900, pay), WEBHOOK_SECRET);
        String receipt = ok(u, "GET", "/api/billing/subscription", null).get("receipts").get(0).get("id").asText();
        assertTrue(call(u, "GET", "/api/billing/receipts/" + receipt, null).text().contains("199.00 INR"));
        assertEquals(404, call(other, "GET", "/api/billing/receipts/" + receipt, null).status());
        assertEquals(200, webhook("{\"event\":\"refund.processed\",\"payload\":{\"refund\":{\"entity\":{\"payment_id\":\"" + pay + "\",\"amount\":19900}}}}", WEBHOOK_SECRET));
        assertTrue(Instant.parse(ok(u, "GET", "/api/plan", null).get("planUntil").asText()).isBefore(Instant.now()));
    }

    @Test
    void eachRenewalChargeHasOneReceipt() {
        User u = register();
        String sub = subscribe(u), pay = "pay_" + UUID.randomUUID();
        long end = Instant.now().plusSeconds(30 * 86400).getEpochSecond();
        webhook(charged(sub, pay, end), WEBHOOK_SECRET);
        webhook(charged(sub, pay, end), WEBHOOK_SECRET);
        assertEquals("PREMIUM", ok(u, "GET", "/api/plan", null).get("plan").asText());
        assertEquals(1, receipts(u));
    }

    @Test
    void aLateMessageDoesNotReviveACancelledSubscription() {
        User u = register();
        String sub = subscribe(u);
        String event = "{\"event\":\"subscription.%s\",\"payload\":{\"subscription\":{\"entity\":{\"id\":\"" + sub + "\",\"status\":\"%s\"}}}}";
        webhook(event.formatted("cancelled", "cancelled"), WEBHOOK_SECRET);
        webhook(event.formatted("authenticated", "authenticated"), WEBHOOK_SECRET);
        assertEquals(0, ok(u, "GET", "/api/billing/subscription", null).get("active").size());
    }

    @Test
    void deletingAnAccountStopsItsSubscriptionFirst() {
        User u = register();
        String sub = subscribe(u);
        webhook(charged(sub, "pay_" + UUID.randomUUID(), Instant.now().plusSeconds(86400).getEpochSecond()), WEBHOOK_SECRET);
        down = true;
        try {
            assertEquals(502, call(u, "POST", "/api/account/delete", Map.of("password", u.password())).status());
            ok(u, "GET", "/api/auth/me", null);
        } finally {
            down = false;
        }
        CALLS.clear();
        ok(u, "POST", "/api/account/delete", Map.of("password", u.password()));
        assertTrue(CALLS.stream().anyMatch(c -> c.startsWith("/v1/subscriptions/" + sub + "/cancel") && c.contains("\"cancel_at_cycle_end\":0")), CALLS.toString());
    }
}
