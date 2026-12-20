package dev.jvmwire.domain;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;

public enum Topic {
    JAVA("Java", "java", "amber"),
    SPRING("Spring", "spring", "green"),
    AI("AI", "ai", "indigo"),
    RELEASE("Releases", "release", "slate"),
    MCP("MCP", "mcp", "teal"),
    SECURITY("Security", "security", "crimson");

    private final String label;
    private final String slug;
    private final String tone;

    Topic(String label, String slug, String tone) {
        this.label = label;
        this.slug = slug;
        this.tone = tone;
    }

    public String label() {
        return label;
    }

    public String slug() {
        return slug;
    }

    public String tone() {
        return tone;
    }

    public static Optional<Topic> fromParam(String raw) {
        if (raw == null || raw.isBlank() || "all".equalsIgnoreCase(raw.trim())) {
            return Optional.empty();
        }
        String normalized = raw.trim().toLowerCase(Locale.ROOT);
        if ("releases".equals(normalized)) {
            return Optional.of(RELEASE);
        }
        return Arrays.stream(values())
                .filter(t -> t.slug.equals(normalized) || t.name().equalsIgnoreCase(normalized))
                .findFirst();
    }

    public static Topic parseOrDefault(String raw, Topic fallback) {
        return fromParam(raw).orElse(fallback);
    }
}
