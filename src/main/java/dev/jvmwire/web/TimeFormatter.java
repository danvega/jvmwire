package dev.jvmwire.web;

import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public final class TimeFormatter {

    private static final DateTimeFormatter EDITORIAL_DATE =
            DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US).withZone(ZoneId.of("UTC"));
    private static final DateTimeFormatter MASTHEAD_DATE =
            DateTimeFormatter.ofPattern("EEEE, MMMM d, yyyy", Locale.US).withZone(ZoneId.of("America/New_York"));
    private static final DateTimeFormatter SHORT_UTC =
            DateTimeFormatter.ofPattern("HH:mm 'UTC'", Locale.US).withZone(ZoneId.of("UTC"));

    private TimeFormatter() {}

    public static String relative(Instant instant, Instant now) {
        if (instant == null) {
            return "never";
        }
        Duration d = Duration.between(instant, now);
        if (d.isNegative()) {
            return "just now";
        }
        long seconds = d.toSeconds();
        if (seconds < 45) {
            return "just now";
        }
        long minutes = d.toMinutes();
        if (minutes < 60) {
            return minutes + "m ago";
        }
        long hours = d.toHours();
        if (hours < 24) {
            return hours + "h ago";
        }
        long days = d.toDays();
        if (days < 7) {
            return days + "d ago";
        }
        return EDITORIAL_DATE.format(instant);
    }

    public static String editorialDate(Instant instant) {
        return instant == null ? "" : EDITORIAL_DATE.format(instant);
    }

    public static String mastheadDate(Instant instant) {
        return MASTHEAD_DATE.format(instant);
    }

    public static String clockUtc(Instant instant) {
        return instant == null ? "--:-- UTC" : SHORT_UTC.format(instant);
    }

    public static String extractDomain(String url) {
        if (url == null || url.isBlank()) {
            return "";
        }
        try {
            String host = URI.create(url).getHost();
            if (host == null) {
                return "";
            }
            return host.startsWith("www.") ? host.substring(4) : host;
        } catch (IllegalArgumentException e) {
            return "";
        }
    }
}
