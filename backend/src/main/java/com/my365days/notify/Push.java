package com.my365days.notify;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.ECDSASigner;
import com.nimbusds.jose.jwk.Curve;
import com.nimbusds.jose.jwk.ECKey;
import com.nimbusds.jose.util.Base64URL;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Browser push is sent without a payload: the message only wakes the app's worker, so no plan details pass through the
 * push service. Mobile push goes through Expo and does carry the reminder text.
 */
@Component
public class Push {
    private static final List<String> HOSTS = List.of("fcm.googleapis.com", "push.services.mozilla.com", "notify.windows.com", "web.push.apple.com");

    public enum Result { SENT, GONE, FAILED }

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private final String publicKey;
    private final String contact;
    private final ECKey key;
    private final List<String> hosts = new ArrayList<>(HOSTS);
    private final boolean expo;
    private final String expoUrl;

    Push(@Value("${push.vapid-public}") String publicKey, @Value("${push.vapid-private}") String privateKey,
         @Value("${push.contact}") String contact, @Value("${push.extra-hosts}") String extra,
         @Value("${push.expo-enabled}") boolean expo, @Value("${push.expo-url}") String expoUrl) {
        this.publicKey = publicKey.trim();
        this.contact = contact.isBlank() ? "mailto:admin@localhost" : contact.trim();
        this.expo = expo;
        this.expoUrl = expoUrl;
        for (String h : extra.split(",")) if (!h.isBlank()) hosts.add(h.trim());
        if (this.publicKey.isEmpty() || privateKey.isBlank()) {
            key = null;
        } else {
            byte[] point = Base64.getUrlDecoder().decode(this.publicKey);
            if (point.length != 65 || point[0] != 4) throw new IllegalStateException("VAPID_PUBLIC_KEY is not an uncompressed P-256 key");
            key = new ECKey.Builder(Curve.P_256, Base64URL.encode(Arrays.copyOfRange(point, 1, 33)), Base64URL.encode(Arrays.copyOfRange(point, 33, 65)))
                    .d(new Base64URL(privateKey.trim())).build();
        }
    }

    public boolean web() {
        return key != null;
    }

    public boolean expo() {
        return expo;
    }

    public String publicKey() {
        return web() ? publicKey : "";
    }

    /** The address comes from the user, so only real push services are contacted. */
    public boolean allowed(String endpoint) {
        try {
            URI u = URI.create(endpoint);
            String host = u.getHost();
            boolean listed = host != null && hosts.stream().anyMatch(h -> host.equals(h) || host.endsWith("." + h));
            boolean local = host != null && (host.equals("localhost") || host.equals("127.0.0.1"));
            return listed && (u.getScheme().equals("https") || local);
        } catch (IllegalArgumentException | NullPointerException e) {
            return false;
        }
    }

    public Result wake(String endpoint) {
        if (!web() || !allowed(endpoint)) return Result.FAILED;
        URI u = URI.create(endpoint);
        try {
            var claims = new JWTClaimsSet.Builder().audience(u.getScheme() + "://" + u.getAuthority()).subject(contact)
                    .expirationTime(Date.from(Instant.now().plus(Duration.ofHours(1)))).build();
            var jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.ES256), claims);
            jwt.sign(new ECDSASigner(key));
            return call(HttpRequest.newBuilder(u).header("Authorization", "vapid t=" + jwt.serialize() + ", k=" + publicKey)
                    .header("TTL", "3600").POST(HttpRequest.BodyPublishers.noBody()));
        } catch (JOSEException e) {
            return Result.FAILED;
        }
    }

    public Result mobile(String token, String body) {
        if (!expo) return Result.FAILED;
        String json = "{\"to\":" + quote(token) + ",\"title\":\"My365Days\",\"body\":" + quote(body) + "}";
        return call(HttpRequest.newBuilder(URI.create(expoUrl)).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json)));
    }

    private Result call(HttpRequest.Builder request) {
        try {
            var response = http.send(request.timeout(Duration.ofSeconds(15)).build(), HttpResponse.BodyHandlers.ofString());
            int s = response.statusCode();
            // Expo reports a dead token inside a successful response.
            if (s == 404 || s == 410 || response.body().contains("DeviceNotRegistered")) return Result.GONE;
            return s < 300 ? Result.SENT : Result.FAILED;
        } catch (IOException e) {
            return Result.FAILED;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return Result.FAILED;
        }
    }

    private static String quote(String s) {
        return new String(com.fasterxml.jackson.core.io.JsonStringEncoder.getInstance().quoteAsString(s)).transform(q -> "\"" + q + "\"");
    }
}
