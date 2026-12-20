package dev.jvmwire.ingest;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import org.jsoup.Jsoup;

public final class TextSanitizer {

    private static final Set<String> TRACKING_PARAMS = Set.of(
            "utm_source", "utm_medium", "utm_campaign", "utm_term", "utm_content", "utm_id",
            "ref", "ref_src", "fbclid", "gclid", "mc_cid", "mc_eid", "source", "spm", "rss"
    );

    private TextSanitizer() {}

    public static String safeHttpUrl(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        try {
            URI uri = URI.create(trimmed);
            String scheme = uri.getScheme();
            if (scheme == null || (!"http".equalsIgnoreCase(scheme) && !"https".equalsIgnoreCase(scheme))) {
                return null;
            }
            if (uri.getHost() == null || uri.getHost().isBlank()) {
                return null;
            }
            return uri.toString();
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public static String canonicalizeUrl(String raw) {
        String safe = safeHttpUrl(raw);
        if (safe == null) {
            return null;
        }
        try {
            URI uri = new URI(safe);
            String scheme = uri.getScheme().toLowerCase(Locale.ROOT);
            String host = uri.getHost().toLowerCase(Locale.ROOT);
            int port = uri.getPort();
            if (("http".equals(scheme) && port == 80) || ("https".equals(scheme) && port == 443)) {
                port = -1;
            }
            String path = uri.getPath();
            if (path == null || path.isEmpty()) {
                path = "/";
            } else if (path.length() > 1 && path.endsWith("/")) {
                path = path.substring(0, path.length() - 1);
            }

            String query = uri.getRawQuery();
            String cleanedQuery = null;
            if (query != null && !query.isBlank()) {
                List<String> kept = Arrays.stream(query.split("&"))
                        .filter(p -> !p.isBlank())
                        .filter(p -> {
                            int eq = p.indexOf('=');
                            String key = (eq >= 0 ? p.substring(0, eq) : p).toLowerCase(Locale.ROOT);
                            return !TRACKING_PARAMS.contains(key) && !key.startsWith("utm_");
                        })
                        .sorted()
                        .collect(Collectors.toList());
                if (!kept.isEmpty()) {
                    cleanedQuery = String.join("&", kept);
                }
            }

            return new URI(scheme, null, host, port, path, cleanedQuery, null).toString();
        } catch (URISyntaxException e) {
            return safe;
        }
    }

    public static String cleanTitle(String raw) {
        if (raw == null) {
            return "";
        }
        String text = Jsoup.parse(raw).text()
                .replaceAll("^(?:Article|News|Video|Presentation|Podcast):\\s+", "")
                .replaceAll("\\s+", " ")
                .trim();
        return text.length() > 260 ? text.substring(0, 257).trim() + "..." : text;
    }

    public static String cleanSummary(String raw, int maxLen) {
        if (raw == null || raw.isBlank()) {
            return "";
        }
        String text = Jsoup.parse(raw).text()
                // Strip decorative emojis / pictographs common in GitHub release headings
                .replaceAll("[\\p{So}\\p{Cs}\\uFE0F\\u200D]+", " ")
                .replaceAll("\\s+", " ")
                .trim();
        if (text.isEmpty()) {
            return "";
        }
        if (text.length() <= maxLen) {
            return text;
        }
        int cut = text.lastIndexOf(' ', maxLen);
        if (cut < maxLen / 2) {
            cut = maxLen;
        }
        return text.substring(0, cut).replaceAll("[,;:\\-–—]+$", "").trim() + "...";
    }

    public static boolean isBareVersionTitle(String title) {
        if (title == null) {
            return false;
        }
        return title.trim().matches("^v?\\d+\\.\\d+(?:\\.\\d+)?(?:[-.](?:M|RC|ALPHA|BETA|SNAPSHOT)\\d*)?$");
    }
}
