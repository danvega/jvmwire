package dev.jvmwire.domain;

/** Editable configuration only. Identity and fetch history stay server-side. */
public record SourceSettings(
        String name, String url, String siteUrl, SourceType sourceType, Topic primaryTopic,
        int trustWeight, int fetchIntervalMinutes, boolean enabled
) {
    public SourceSettings {
        name = name == null ? "" : name.strip();
        url = url == null ? "" : url.strip();
        siteUrl = siteUrl == null ? "" : siteUrl.strip();
    }

    public static SourceSettings from(Source s) {
        return new SourceSettings(s.name(), s.url(), s.siteUrl(), s.sourceType(), s.primaryTopic(),
                s.trustWeight(), s.fetchIntervalMinutes(), s.enabled());
    }
}
