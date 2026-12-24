package com.my365days.billing;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.my365days.core.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.Signature;
import java.security.spec.PKCS8EncodedKeySpec;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

/**
 * Checks an in-app purchase with Apple or Google before granting a plan. Nothing the phone says is trusted except the purchase
 * reference, which is looked up with the store. Sending the same reference again restores the purchase.
 */
@RestController
@RequestMapping("/api/billing/store")
public class StoreController {
    public record Purchase(@NotBlank @Pattern(regexp = "[A-Za-z0-9._\\-]{1,1000}") String reference) {}
    record Verified(String token, String product, Instant expires) {}

    private final Db db;
    private final Current current;
    private final ObjectMapper json;
    private final Environment env;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    StoreController(Db db, Current current, ObjectMapper json, Environment env) {
        this.db = db;
        this.current = current;
        this.json = json;
        this.env = env;
    }

    private String setting(String name) {
        return env.getProperty("store." + name, "").trim();
    }

    /** product_id:PLAN, comma separated. */
    private Map<String, String> products() {
        Map<String, String> out = new LinkedHashMap<>();
        for (String item : setting("products").split(",")) {
            String[] p = item.trim().split(":");
            if (p.length == 2 && List.of("PREMIUM", "FAMILY", "BUSINESS").contains(p[1])) out.put(p[0], p[1]);
        }
        return out;
    }

    private boolean ready(String store) {
        if (products().isEmpty()) return false;
        return store.equals("APPLE")
                ? !setting("apple-issuer-id").isEmpty() && !setting("apple-key-id").isEmpty() && !setting("apple-private-key").isEmpty() && !setting("apple-bundle-id").isEmpty()
                : !setting("google-package").isEmpty() && !setting("google-service-account").isEmpty();
    }

    @GetMapping
    public Map<String, Object> status() {
        return Map.of("apple", ready("APPLE"), "google", ready("GOOGLE"), "products", products().keySet());
    }

    @PostMapping("/{store}")
    public Map<String, Object> verify(@PathVariable String store, @Valid @RequestBody Purchase purchase) {
        if (!store.equals("APPLE") && !store.equals("GOOGLE")) throw ApiException.notFound("Unknown store");
        if (!ready(store)) throw ApiException.bad("Store purchases are not set up on this server");
        Verified v = store.equals("APPLE") ? apple(purchase.reference()) : google(purchase.reference());
        String plan = products().get(v.product());
        if (plan == null) throw ApiException.bad("That product is not sold here");
        if (!v.expires().isAfter(Instant.now())) throw ApiException.bad("That purchase has ended");
        UUID user = current.user();
        // One purchase belongs to one account.
        var owner = db.find("select user_id from store_purchase where store = ? and token = ?", store, v.token());
        if (owner.isPresent() && !owner.get().get("userId").equals(user)) throw new ApiException(HttpStatus.CONFLICT, "That purchase is used by another account");
        db.update("""
                insert into store_purchase(store, token, user_id, product, plan, expires_at) values (?,?,?,?,?,?)
                on conflict (store, token) do update set expires_at = excluded.expires_at, product = excluded.product, plan = excluded.plan, verified_at = now()""",
                store, v.token(), user, v.product(), plan, v.expires());
        db.update("""
                update app_user set plan_until = case when plan = ? and plan_until > ? then plan_until else ? end, plan = ? where id = ?""",
                plan, v.expires(), v.expires(), plan, user);
        return Map.of("plan", plan, "until", v.expires());
    }

    private Verified apple(String transactionId) {
        if (!transactionId.matches("[0-9]+")) throw ApiException.bad("Unknown purchase");
        String host = "true".equals(setting("apple-sandbox")) ? "https://api.storekit-sandbox.itunes.apple.com" : "https://api.storekit.itunes.apple.com";
        long now = Instant.now().getEpochSecond();
        String token = jwt(Map.of("alg", "ES256", "kid", setting("apple-key-id"), "typ", "JWT"),
                Map.of("iss", setting("apple-issuer-id"), "iat", now, "exp", now + 600, "aud", "appstoreconnect-v1", "bid", setting("apple-bundle-id")),
                key(setting("apple-private-key"), "EC"), "SHA256withECDSAinP1363Format");
        JsonNode r = send(HttpRequest.newBuilder(URI.create(host + "/inApps/v1/transactions/" + transactionId)).header("Authorization", "Bearer " + token).GET());
        String[] parts = r.path("signedTransactionInfo").asText("").split("\\.");
        if (parts.length != 3) throw ApiException.bad("Apple did not recognise the purchase");
        try {
            // Read straight from Apple over TLS, so the payload is taken as Apple's.
            JsonNode t = json.readTree(Base64.getUrlDecoder().decode(parts[1]));
            if (!setting("apple-bundle-id").equals(t.path("bundleId").asText()) || t.hasNonNull("revocationDate")) throw ApiException.bad("That purchase is not valid");
            return new Verified(t.path("originalTransactionId").asText(), t.path("productId").asText(), Instant.ofEpochMilli(t.path("expiresDate").asLong()));
        } catch (IOException e) {
            throw ApiException.bad("Apple's reply was not understood");
        }
    }

    private Verified google(String purchaseToken) {
        try {
            JsonNode account = json.readTree(Base64.getDecoder().decode(setting("google-service-account")));
            long now = Instant.now().getEpochSecond();
            String assertion = jwt(Map.of("alg", "RS256", "typ", "JWT"),
                    Map.of("iss", account.path("client_email").asText(), "scope", "https://www.googleapis.com/auth/androidpublisher",
                            "aud", "https://oauth2.googleapis.com/token", "iat", now, "exp", now + 600),
                    key(account.path("private_key").asText(), "RSA"), "SHA256withRSA");
            String access = send(HttpRequest.newBuilder(URI.create("https://oauth2.googleapis.com/token")).header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString("grant_type=urn%3Aietf%3Aparams%3Aoauth%3Agrant-type%3Ajwt-bearer&assertion=" + assertion)))
                    .path("access_token").asText("");
            String base = "https://androidpublisher.googleapis.com/androidpublisher/v3/applications/"
                    + URLEncoder.encode(setting("google-package"), StandardCharsets.UTF_8) + "/purchases/";
            JsonNode r = send(HttpRequest.newBuilder(URI.create(base + "subscriptionsv2/tokens/" + purchaseToken)).header("Authorization", "Bearer " + access).GET());
            String state = r.path("subscriptionState").asText();
            // A cancelled subscription keeps working until it expires.
            if (!List.of("SUBSCRIPTION_STATE_ACTIVE", "SUBSCRIPTION_STATE_IN_GRACE_PERIOD", "SUBSCRIPTION_STATE_CANCELED").contains(state))
                throw ApiException.bad("That purchase is not active");
            JsonNode item = r.path("lineItems").path(0);
            String product = item.path("productId").asText("");
            Instant expires = Instant.parse(item.path("expiryTime").asText());
            // Google refunds a purchase that is not acknowledged within three days.
            if ("ACKNOWLEDGEMENT_STATE_PENDING".equals(r.path("acknowledgementState").asText()) && products().containsKey(product))
                send(HttpRequest.newBuilder(URI.create(base + "subscriptions/" + URLEncoder.encode(product, StandardCharsets.UTF_8) + "/tokens/" + purchaseToken + ":acknowledge"))
                        .header("Authorization", "Bearer " + access).header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString("{}")));
            return new Verified(purchaseToken, product, expires);
        } catch (IOException | java.time.format.DateTimeParseException | IllegalArgumentException e) {
            throw ApiException.bad("Google's reply or the server setting was not understood");
        }
    }

    private String jwt(Map<String, Object> header, Map<String, Object> claims, PrivateKey key, String algorithm) {
        try {
            var b64 = Base64.getUrlEncoder().withoutPadding();
            String body = b64.encodeToString(json.writeValueAsBytes(header)) + "." + b64.encodeToString(json.writeValueAsBytes(claims));
            Signature s = Signature.getInstance(algorithm);
            s.initSign(key);
            s.update(body.getBytes(StandardCharsets.US_ASCII));
            return body + "." + b64.encodeToString(s.sign());
        } catch (IOException | GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    private static PrivateKey key(String pem, String type) {
        try {
            String body = pem.contains("BEGIN") ? pem : new String(Base64.getDecoder().decode(pem), StandardCharsets.US_ASCII);
            byte[] der = Base64.getMimeDecoder().decode(body.replaceAll("-----[^-]+-----", ""));
            return KeyFactory.getInstance(type).generatePrivate(new PKCS8EncodedKeySpec(der));
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            throw ApiException.bad("The store key on the server cannot be read");
        }
    }

    private JsonNode send(HttpRequest.Builder request) {
        try {
            var r = http.send(request.timeout(Duration.ofSeconds(30)).build(), HttpResponse.BodyHandlers.ofString());
            if (r.statusCode() >= 300) throw new ApiException(HttpStatus.BAD_GATEWAY, "The store refused the request (" + r.statusCode() + ")");
            return r.body().isBlank() ? json.createObjectNode() : json.readTree(r.body());
        } catch (IOException e) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "The store could not be reached");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ApiException(HttpStatus.BAD_GATEWAY, "The request was interrupted");
        }
    }
}
