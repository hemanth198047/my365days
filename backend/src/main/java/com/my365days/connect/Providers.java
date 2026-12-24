package com.my365days.connect;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.my365days.core.ApiException;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/** The outside services: their addresses, sign-in details and what is read from each. */
@Component
public class Providers {
    public enum Id { GOOGLE, MICROSOFT, TODOIST, NOTION }

    public record Event(String id, String title, Instant start, Instant end) {}
    public record Todo(String id, String title, LocalDate due) {}
    public record Token(String access, String refresh, Instant expires) {}

    private static final int MAX_PAGES = 10;

    private final Environment env;
    private final ObjectMapper json;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    Providers(Environment env, ObjectMapper json) {
        this.env = env;
        this.json = json;
    }

    public boolean configured(Id p) {
        return !setting(p, "id").isEmpty() && !setting(p, "secret").isEmpty();
    }

    private String setting(Id p, String name) {
        return env.getProperty("connect." + p.name().toLowerCase(Locale.ROOT) + "." + name, "").trim();
    }

    /** All provider traffic goes to the real host over https, unless a test stand-in is configured. */
    private String url(String real) {
        String test = env.getProperty("connect.test-base-url", "");
        return test.isBlank() ? real : test + "/" + real.substring("https://".length());
    }

    public String authorizeUrl(Id p, String redirect, String state) {
        Map<String, String> q = new LinkedHashMap<>();
        q.put("client_id", setting(p, "id"));
        q.put("state", state);
        String address = switch (p) {
            case GOOGLE -> {
                q.put("redirect_uri", redirect);
                q.put("response_type", "code");
                q.put("access_type", "offline");
                q.put("prompt", "consent");
                q.put("scope", "https://www.googleapis.com/auth/calendar.readonly https://www.googleapis.com/auth/calendar.events https://www.googleapis.com/auth/tasks.readonly https://www.googleapis.com/auth/drive.file");
                yield "https://accounts.google.com/o/oauth2/v2/auth";
            }
            case MICROSOFT -> {
                q.put("redirect_uri", redirect);
                q.put("response_type", "code");
                q.put("scope", "offline_access Calendars.ReadWrite Tasks.Read Files.ReadWrite");
                yield "https://login.microsoftonline.com/common/oauth2/v2.0/authorize";
            }
            case TODOIST -> {
                q.put("scope", "data:read");
                yield "https://todoist.com/oauth/authorize";
            }
            case NOTION -> {
                q.put("redirect_uri", redirect);
                q.put("response_type", "code");
                q.put("owner", "user");
                yield "https://api.notion.com/v1/oauth/authorize";
            }
        };
        return url(address) + "?" + form(q);
    }

    public Token exchange(Id p, String code, String redirect) {
        Map<String, String> body = new LinkedHashMap<>();
        body.put("grant_type", "authorization_code");
        body.put("code", code);
        body.put("redirect_uri", redirect);
        return token(p, body);
    }

    public Token refresh(Id p, String refresh) {
        Map<String, String> body = new LinkedHashMap<>();
        body.put("grant_type", "refresh_token");
        body.put("refresh_token", refresh);
        Token t = token(p, body);
        return t.refresh() == null ? new Token(t.access(), refresh, t.expires()) : t;
    }

    private Token token(Id p, Map<String, String> body) {
        String address = switch (p) {
            case GOOGLE -> "https://oauth2.googleapis.com/token";
            case MICROSOFT -> "https://login.microsoftonline.com/common/oauth2/v2.0/token";
            case TODOIST -> "https://todoist.com/oauth/access_token";
            case NOTION -> "https://api.notion.com/v1/oauth/token";
        };
        var request = HttpRequest.newBuilder(URI.create(url(address)));
        if (p == Id.NOTION) {
            request.header("Authorization", "Basic " + Base64.getEncoder().encodeToString((setting(p, "id") + ":" + setting(p, "secret")).getBytes(StandardCharsets.UTF_8)))
                    .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(write(body)));
        } else {
            body.put("client_id", setting(p, "id"));
            body.put("client_secret", setting(p, "secret"));
            request.header("Content-Type", "application/x-www-form-urlencoded").POST(HttpRequest.BodyPublishers.ofString(form(body)));
        }
        JsonNode r = send(request);
        String access = r.path("access_token").asText("");
        if (access.isEmpty()) throw new ApiException(HttpStatus.BAD_GATEWAY, "The service did not grant access");
        Instant expires = r.has("expires_in") ? Instant.now().plusSeconds(r.path("expires_in").asLong() - 60) : null;
        return new Token(access, r.path("refresh_token").asText(null), expires);
    }

    public List<Event> events(Id p, String token, Instant from, Instant to, ZoneId zone) {
        List<Event> out = new ArrayList<>();
        if (p == Id.GOOGLE) {
            String base = "https://www.googleapis.com/calendar/v3/calendars/primary/events?singleEvents=true&maxResults=250&timeMin=" + enc(from.toString()) + "&timeMax=" + enc(to.toString());
            String page = null;
            for (int i = 0; i < MAX_PAGES; i++) {
                JsonNode r = get(p, token, url(base + (page == null ? "" : "&pageToken=" + enc(page))));
                for (JsonNode e : r.path("items")) {
                    String start = e.at("/start/dateTime").asText(""), end = e.at("/end/dateTime").asText("");
                    // All-day events have only a date and are left out, as with calendar files.
                    if (!start.isEmpty() && !end.isEmpty() && !"cancelled".equals(e.path("status").asText()))
                        out.add(new Event(e.path("id").asText(), e.path("summary").asText("(no title)"), OffsetDateTime.parse(start).toInstant(), OffsetDateTime.parse(end).toInstant()));
                }
                page = r.path("nextPageToken").asText(null);
                if (page == null) break;
            }
        } else if (p == Id.MICROSOFT) {
            String next = url("https://graph.microsoft.com/v1.0/me/calendarView?$top=100&startDateTime=" + enc(from.toString()) + "&endDateTime=" + enc(to.toString()));
            for (int i = 0; i < MAX_PAGES && next != null; i++) {
                JsonNode r = get(p, token, next);
                for (JsonNode e : r.path("value"))
                    if (!e.path("isAllDay").asBoolean() && !e.path("isCancelled").asBoolean())
                        out.add(new Event(e.path("id").asText(), e.path("subject").asText("(no title)"),
                                LocalDateTime.parse(e.at("/start/dateTime").asText()).toInstant(ZoneOffset.UTC),
                                LocalDateTime.parse(e.at("/end/dateTime").asText()).toInstant(ZoneOffset.UTC)));
                next = nextLink(r);
            }
        }
        return out;
    }

    public List<Todo> todos(Id p, String token) {
        List<Todo> out = new ArrayList<>();
        switch (p) {
            case GOOGLE -> {
                String page = null;
                for (int i = 0; i < MAX_PAGES; i++) {
                    JsonNode r = get(p, token, url("https://tasks.googleapis.com/tasks/v1/lists/@default/tasks?showCompleted=false&maxResults=100" + (page == null ? "" : "&pageToken=" + enc(page))));
                    for (JsonNode t : r.path("items")) out.add(new Todo(t.path("id").asText(), t.path("title").asText(""), date(t.path("due").asText(""))));
                    page = r.path("nextPageToken").asText(null);
                    if (page == null) break;
                }
            }
            case MICROSOFT -> {
                for (JsonNode list : get(p, token, url("https://graph.microsoft.com/v1.0/me/todo/lists")).path("value")) {
                    String next = url("https://graph.microsoft.com/v1.0/me/todo/lists/" + enc(list.path("id").asText()) + "/tasks?$filter=" + enc("status ne 'completed'"));
                    for (int i = 0; i < MAX_PAGES && next != null; i++) {
                        JsonNode r = get(p, token, next);
                        for (JsonNode t : r.path("value")) out.add(new Todo(t.path("id").asText(), t.path("title").asText(""), date(t.at("/dueDateTime/dateTime").asText(""))));
                        next = nextLink(r);
                    }
                }
            }
            case TODOIST -> {
                String cursor = null;
                for (int i = 0; i < MAX_PAGES; i++) {
                    JsonNode r = get(p, token, url("https://api.todoist.com/api/v1/tasks?limit=100" + (cursor == null ? "" : "&cursor=" + enc(cursor))));
                    for (JsonNode t : r.path("results")) out.add(new Todo(t.path("id").asText(), t.path("content").asText(""), date(t.at("/due/date").asText(""))));
                    cursor = r.path("next_cursor").asText(null);
                    if (cursor == null) break;
                }
            }
            // Notion has no single task list, so the titles of the pages shared during sign-in are brought in.
            case NOTION -> {
                String cursor = null;
                for (int i = 0; i < MAX_PAGES; i++) {
                    Map<String, Object> body = new LinkedHashMap<>(Map.of("page_size", 100, "filter", Map.of("property", "object", "value", "page")));
                    if (cursor != null) body.put("start_cursor", cursor);
                    JsonNode r = send(HttpRequest.newBuilder(URI.create(url("https://api.notion.com/v1/search")))
                            .header("Authorization", "Bearer " + token).header("Notion-Version", "2025-09-03").header("Content-Type", "application/json")
                            .POST(HttpRequest.BodyPublishers.ofString(write(body))));
                    for (JsonNode page : r.path("results"))
                        for (JsonNode property : page.path("properties"))
                            if ("title".equals(property.path("type").asText())) {
                                StringBuilder title = new StringBuilder();
                                property.path("title").forEach(x -> title.append(x.path("plain_text").asText("")));
                                out.add(new Todo(page.path("id").asText(), title.toString(), null));
                            }
                    cursor = r.path("next_cursor").asText(null);
                    if (cursor == null) break;
                }
            }
        }
        out.removeIf(t -> t.title().isBlank());
        return out;
    }

    /** Adds one event to the user's calendar and returns its id. */
    public String createEvent(Id p, String token, String title, Instant start, Instant end) {
        String address;
        Map<String, Object> body;
        if (p == Id.GOOGLE) {
            address = "https://www.googleapis.com/calendar/v3/calendars/primary/events";
            body = Map.of("summary", title, "description", "Added by My365Days",
                    "start", Map.of("dateTime", start.toString()), "end", Map.of("dateTime", end.toString()));
        } else if (p == Id.MICROSOFT) {
            address = "https://graph.microsoft.com/v1.0/me/events";
            body = Map.of("subject", title,
                    "start", Map.of("dateTime", LocalDateTime.ofInstant(start, ZoneOffset.UTC).toString(), "timeZone", "UTC"),
                    "end", Map.of("dateTime", LocalDateTime.ofInstant(end, ZoneOffset.UTC).toString(), "timeZone", "UTC"));
        } else {
            throw ApiException.bad("That service has no calendar here");
        }
        String id = send(HttpRequest.newBuilder(URI.create(url(address))).header("Authorization", "Bearer " + token)
                .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(write(body)))).path("id").asText("");
        if (id.isEmpty()) throw new ApiException(HttpStatus.BAD_GATEWAY, "The service did not add the event");
        return id;
    }

    /** Removes an event this app added earlier. One already deleted is not an error. */
    public void deleteEvent(Id p, String token, String id) {
        String address = p == Id.GOOGLE ? "https://www.googleapis.com/calendar/v3/calendars/primary/events/" : "https://graph.microsoft.com/v1.0/me/events/";
        try {
            var r = http.send(HttpRequest.newBuilder(URI.create(url(address + enc(id)))).header("Authorization", "Bearer " + token)
                    .timeout(Duration.ofSeconds(30)).DELETE().build(), HttpResponse.BodyHandlers.discarding());
            if (r.statusCode() >= 300 && r.statusCode() != 404 && r.statusCode() != 410)
                throw new ApiException(HttpStatus.BAD_GATEWAY, "The service refused the request (" + r.statusCode() + ")");
        } catch (IOException e) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "The service could not be reached");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ApiException(HttpStatus.BAD_GATEWAY, "The request was interrupted");
        }
    }

    /** Writes one backup file to the user's own drive. */
    public void backup(Id p, String token, String name, byte[] content) {
        if (p == Id.GOOGLE) {
            String boundary = "my365-" + UUID.randomUUID();
            String head = "--" + boundary + "\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n" + write(Map.of("name", name))
                    + "\r\n--" + boundary + "\r\nContent-Type: application/json\r\n\r\n";
            send(HttpRequest.newBuilder(URI.create(url("https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart")))
                    .header("Authorization", "Bearer " + token).header("Content-Type", "multipart/related; boundary=" + boundary)
                    .POST(HttpRequest.BodyPublishers.ofByteArrays(List.of(head.getBytes(StandardCharsets.UTF_8), content,
                            ("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8)))));
        } else if (p == Id.MICROSOFT) {
            send(HttpRequest.newBuilder(URI.create(url("https://graph.microsoft.com/v1.0/me/drive/root:/My365Days/" + enc(name) + ":/content")))
                    .header("Authorization", "Bearer " + token).header("Content-Type", "application/json")
                    .PUT(HttpRequest.BodyPublishers.ofByteArray(content)));
        } else {
            throw ApiException.bad("That service does not store files");
        }
    }

    /** Next-page links are followed only within the same API, so a token is never sent elsewhere. */
    private String nextLink(JsonNode r) {
        String next = r.path("@odata.nextLink").asText(null);
        return next != null && next.startsWith(url("https://graph.microsoft.com/")) ? next : null;
    }

    private JsonNode get(Id p, String token, String address) {
        var request = HttpRequest.newBuilder(URI.create(address)).header("Authorization", "Bearer " + token).GET();
        if (p == Id.MICROSOFT) request.header("Prefer", "outlook.timezone=\"UTC\"");
        return send(request);
    }

    private JsonNode send(HttpRequest.Builder request) {
        try {
            var r = http.send(request.timeout(Duration.ofSeconds(30)).build(), HttpResponse.BodyHandlers.ofString());
            if (r.statusCode() >= 300) throw new ApiException(HttpStatus.BAD_GATEWAY, "The service refused the request (" + r.statusCode() + ")");
            return r.body().isBlank() ? json.createObjectNode() : json.readTree(r.body());
        } catch (IOException e) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "The service could not be reached");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ApiException(HttpStatus.BAD_GATEWAY, "The request was interrupted");
        }
    }

    private String write(Object o) {
        try {
            return json.writeValueAsString(o);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static LocalDate date(String s) {
        return s.length() >= 10 ? LocalDate.parse(s.substring(0, 10)) : null;
    }

    private static String enc(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8).replace("+", "%20");
    }

    private static String form(Map<String, String> m) {
        StringJoiner j = new StringJoiner("&");
        m.forEach((k, v) -> j.add(enc(k) + "=" + enc(v)));
        return j.toString();
    }
}
