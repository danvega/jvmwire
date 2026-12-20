package dev.jvmwire.web;

import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Holds the Google Analytics measurement ID for the page layout, like {@link Assets} holds asset paths.
 * A blank or malformed ID renders no tag, so local runs and tests never send data.
 */
@Component
public final class Analytics {
    private static final Pattern MEASUREMENT_ID = Pattern.compile("G-[A-Z0-9]{4,20}");
    private static volatile String measurementId = "";

    Analytics(@Value("${jvmwire.analytics.measurement-id:}") String id) {
        configure(id);
    }

    public static String measurementId() {
        return measurementId;
    }

    public static boolean enabled() {
        return !measurementId.isEmpty();
    }

    static void configure(String id) {
        String trimmed = id == null ? "" : id.strip();
        measurementId = MEASUREMENT_ID.matcher(trimmed).matches() ? trimmed : "";
    }
}
