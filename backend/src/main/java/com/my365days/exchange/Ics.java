package com.my365days.exchange;

import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

/** The small part of iCalendar (RFC 5545) the planner needs. */
public final class Ics {
    private Ics() {}

    public record Event(String uid, String title, Instant start, Instant end) {}
    public record Parsed(List<Event> events, int skipped) {}

    private static final DateTimeFormatter LOCAL = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss");
    private static final DateTimeFormatter UTC = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'").withZone(ZoneOffset.UTC);

    public static String write(List<Event> events, Instant stamp) {
        StringBuilder out = new StringBuilder("BEGIN:VCALENDAR\r\nVERSION:2.0\r\nPRODID:-//My365Days//EN\r\n");
        for (Event e : events) {
            out.append("BEGIN:VEVENT\r\n");
            line(out, "UID:" + e.uid());
            line(out, "DTSTAMP:" + UTC.format(stamp));
            line(out, "DTSTART:" + UTC.format(e.start()));
            line(out, "DTEND:" + UTC.format(e.end()));
            line(out, "SUMMARY:" + escape(e.title()));
            out.append("END:VEVENT\r\n");
        }
        return out.append("END:VCALENDAR\r\n").toString();
    }

    private static void line(StringBuilder out, String text) {
        // Lines are folded at 75 characters, without splitting a surrogate pair.
        int from = 0;
        while (text.length() - from > 60) {
            int to = from + 60;
            if (Character.isHighSurrogate(text.charAt(to - 1))) to--;
            out.append(text, from, to).append("\r\n ");
            from = to;
        }
        out.append(text.substring(from)).append("\r\n");
    }

    static String escape(String s) {
        return s.replace("\\", "\\\\").replace(";", "\\;").replace(",", "\\,").replace("\r", "").replace("\n", "\\n");
    }

    private static String unescape(String s) {
        return s.replace("\\n", " ").replace("\\N", " ").replace("\\,", ",").replace("\\;", ";").replace("\\\\", "\\");
    }

    /** Timed, single events only. All-day and repeating events are counted as skipped. */
    public static Parsed parse(String text, ZoneId fallback) {
        List<Event> events = new ArrayList<>();
        int skipped = 0;
        Map<String, String> fields = null;
        Map<String, ZoneId> zones = new HashMap<>();
        for (String line : text.replace("\r\n", "\n").replaceAll("\n[ \t]", "").split("\n")) {
            if (line.equals("BEGIN:VEVENT")) {
                fields = new HashMap<>();
                zones.clear();
            } else if (line.equals("END:VEVENT") && fields != null) {
                try {
                    if (fields.containsKey("RRULE")) throw new IllegalArgumentException("repeats");
                    Instant start = time(fields.get("DTSTART"), zones.getOrDefault("DTSTART", fallback));
                    Instant end = fields.containsKey("DTEND") ? time(fields.get("DTEND"), zones.getOrDefault("DTEND", fallback)) : start.plusSeconds(3600);
                    if (!end.isAfter(start) || Duration.between(start, end).toDays() > 31) throw new IllegalArgumentException("length");
                    String title = unescape(fields.getOrDefault("SUMMARY", "(no title)")).trim();
                    String uid = fields.getOrDefault("UID", title + start);
                    events.add(new Event(cut(uid, 200), cut(title, 300), start, end));
                } catch (RuntimeException e) {
                    skipped++;
                }
                fields = null;
            } else if (fields != null) {
                int colon = line.indexOf(':');
                if (colon < 0) continue;
                String head = line.substring(0, colon);
                String name = head.split(";", 2)[0];
                int tz = head.indexOf("TZID=");
                if (tz >= 0) {
                    try {
                        zones.put(name, ZoneId.of(head.substring(tz + 5).split(";")[0].replace("\"", "")));
                    } catch (DateTimeException ignored) {
                        // Unknown zone names fall back to the account's time zone.
                    }
                }
                fields.putIfAbsent(name, line.substring(colon + 1));
            }
        }
        return new Parsed(events, skipped);
    }

    private static Instant time(String value, ZoneId zone) {
        if (value.endsWith("Z")) return LocalDateTime.parse(value.substring(0, value.length() - 1), LOCAL).toInstant(ZoneOffset.UTC);
        return LocalDateTime.parse(value, LOCAL).atZone(zone).toInstant();
    }

    private static String cut(String s, int max) {
        return s.length() > max ? s.substring(0, max) : s;
    }
}
