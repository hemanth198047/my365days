package com.my365days.ai;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.my365days.core.ApiException;
import java.time.Duration;
import java.util.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/** One interface over the supported providers. Keys stay on the server. Request and reply bodies are never logged. */
@Component
public class LlmClient {
    public record Message(String role, String content) {}
    public record Reply(String text, int inputTokens, int outputTokens, String provider, String model) {}

    private static final int MAX_OUTPUT = 4000;
    private static final ObjectMapper JSON = new ObjectMapper();

    public final String provider;
    public final String model;
    private final String key;
    private final String base;
    private final RestClient http;

    /** Used only when the first provider cannot answer. */
    private final LlmClient fallback;

    @Autowired
    LlmClient(@Value("${ai.provider}") String provider, @Value("${ai.model}") String model,
              @Value("${ai.api-key}") String key, @Value("${ai.base-url}") String base,
              @Value("${ai.fallback-provider:}") String otherProvider, @Value("${ai.fallback-model:}") String otherModel,
              @Value("${ai.fallback-api-key:}") String otherKey, @Value("${ai.fallback-base-url:}") String otherBase) {
        this(provider, model, key, base, new LlmClient(otherProvider, otherModel, otherKey, otherBase, null));
    }

    private LlmClient(String provider, String model, String key, String base, LlmClient fallback) {
        this.fallback = fallback;
        this.provider = provider.trim().toLowerCase(Locale.ROOT);
        this.model = model.trim();
        this.key = key.trim();
        this.base = !base.isBlank() ? base.trim() : switch (this.provider) {
            case "anthropic" -> "https://api.anthropic.com";
            case "openai" -> "https://api.openai.com";
            case "gemini" -> "https://generativelanguage.googleapis.com";
            case "ollama" -> "http://localhost:11434";
            default -> "";
        };
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(10));
        factory.setReadTimeout(Duration.ofSeconds(150));
        this.http = RestClient.builder().requestFactory(factory).build();
    }

    public boolean configured() {
        return List.of("anthropic", "openai", "gemini", "ollama").contains(provider) && !model.isEmpty()
                && (!key.isEmpty() || provider.equals("ollama"));
    }

    public Reply complete(String system, List<Message> messages) {
        if (!configured()) throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "AI is not configured on this server");
        try {
            return attempt(system, messages);
        } catch (ApiException e) {
            if (fallback == null || !fallback.configured()) throw e;
            return fallback.attempt(system, messages);
        }
    }

    private Reply attempt(String system, List<Message> messages) {
        for (int attempt = 1; ; attempt++) {
            try {
                return send(system, messages);
            } catch (RestClientResponseException e) {
                boolean retry = e.getStatusCode().value() == 429 || e.getStatusCode().is5xxServerError();
                if (!retry || attempt == 2)
                    throw new ApiException(HttpStatus.BAD_GATEWAY, "The AI provider refused the request (" + e.getStatusCode().value() + ")");
                pause();
            } catch (RestClientException e) {
                if (attempt == 2) throw new ApiException(HttpStatus.BAD_GATEWAY, "The AI provider could not be reached");
                pause();
            }
        }
    }

    private Reply send(String system, List<Message> messages) {
        List<Map<String, String>> plain = messages.stream().map(m -> Map.of("role", m.role(), "content", m.content())).toList();
        List<Map<String, String>> withSystem = new ArrayList<>();
        withSystem.add(Map.of("role", "system", "content", system));
        withSystem.addAll(plain);
        return switch (provider) {
            case "anthropic" -> {
                JsonNode r = post("/v1/messages", Map.of("model", model, "max_tokens", MAX_OUTPUT, "system", system, "messages", plain),
                        Map.of("x-api-key", key, "anthropic-version", "2023-06-01"));
                StringBuilder text = new StringBuilder();
                r.path("content").forEach(c -> text.append(c.path("text").asText("")));
                yield reply(text.toString(), r.at("/usage/input_tokens"), r.at("/usage/output_tokens"));
            }
            case "openai" -> {
                JsonNode r = post("/v1/chat/completions", Map.of("model", model, "messages", withSystem, "max_completion_tokens", MAX_OUTPUT),
                        Map.of("Authorization", "Bearer " + key));
                yield reply(r.at("/choices/0/message/content").asText(""), r.at("/usage/prompt_tokens"), r.at("/usage/completion_tokens"));
            }
            case "gemini" -> {
                var contents = messages.stream().map(m -> Map.of("role", m.role().equals("assistant") ? "model" : "user",
                        "parts", List.of(Map.of("text", m.content())))).toList();
                JsonNode r = post("/v1beta/models/" + model + ":generateContent", Map.of(
                        "systemInstruction", Map.of("parts", List.of(Map.of("text", system))), "contents", contents,
                        "generationConfig", Map.of("maxOutputTokens", MAX_OUTPUT)), Map.of("x-goog-api-key", key));
                StringBuilder text = new StringBuilder();
                r.at("/candidates/0/content/parts").forEach(p -> text.append(p.path("text").asText("")));
                yield reply(text.toString(), r.at("/usageMetadata/promptTokenCount"), r.at("/usageMetadata/candidatesTokenCount"));
            }
            default -> {
                JsonNode r = post("/api/chat", Map.of("model", model, "messages", withSystem, "stream", false), Map.of());
                yield reply(r.at("/message/content").asText(""), r.path("prompt_eval_count"), r.path("eval_count"));
            }
        };
    }

    private JsonNode post(String path, Object body, Map<String, String> headers) {
        var request = http.post().uri(base + path).contentType(MediaType.APPLICATION_JSON);
        headers.forEach(request::header);
        byte[] bytes;
        try {
            // Sent as bytes so the request carries a Content-Length rather than being chunked.
            bytes = JSON.writeValueAsBytes(body);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
        JsonNode out = request.body(bytes).retrieve().body(JsonNode.class);
        if (out == null) throw new ApiException(HttpStatus.BAD_GATEWAY, "The AI provider sent an empty reply");
        return out;
    }

    private Reply reply(String text, JsonNode in, JsonNode out) {
        if (text.isBlank()) throw new ApiException(HttpStatus.BAD_GATEWAY, "The AI provider sent no text");
        return new Reply(text, in.asInt(0), out.asInt(0), provider, model);
    }

    private static void pause() {
        try {
            Thread.sleep(1500);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
