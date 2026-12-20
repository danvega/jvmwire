package dev.jvmwire.ingest;

import com.rometools.rome.feed.synd.SyndContent;
import com.rometools.rome.feed.synd.SyndEntry;
import com.rometools.rome.feed.synd.SyndFeed;
import com.rometools.rome.io.SyndFeedInput;
import com.rometools.rome.io.XmlReader;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class RssAtomParser {

    public record ParsedItem(
            String externalId,
            String url,
            String title,
            String summary,
            String author,
            String imageUrl,
            Integer points,
            String commentsUrl,
            Instant publishedAt
    ) {}

    public List<ParsedItem> parse(byte[] body, int maxItems) throws Exception {
        byte[] cleaned = stripLeadingBomAndWhitespace(body);
        SyndFeedInput input = new SyndFeedInput();
        input.setAllowDoctypes(false);
        SyndFeed feed;
        try (XmlReader reader = new XmlReader(new ByteArrayInputStream(cleaned))) {
            feed = input.build(reader);
        }

        List<ParsedItem> items = new ArrayList<>();
        Instant now = Instant.now();
        int limit = Math.max(1, maxItems);

        for (SyndEntry entry : feed.getEntries()) {
            if (items.size() >= limit) {
                break;
            }
            String url = TextSanitizer.safeHttpUrl(entry.getLink());
            if (url == null && entry.getUri() != null) {
                url = TextSanitizer.safeHttpUrl(entry.getUri());
            }
            if (url == null) {
                continue;
            }

            String title = TextSanitizer.cleanTitle(entry.getTitle());
            if (title.isBlank()) {
                continue;
            }

            String rawSummary = extractSummary(entry);
            String summary = TextSanitizer.cleanSummary(rawSummary, 340);
            String author = entry.getAuthor() == null || entry.getAuthor().isBlank() ? null : entry.getAuthor().trim();
            if (author != null && author.length() > 120) {
                author = author.substring(0, 120).trim();
            }

            Instant published = pickTimestamp(entry.getPublishedDate(), entry.getUpdatedDate(), now);
            String externalId = entry.getUri() != null && !entry.getUri().isBlank() ? entry.getUri().trim() : url;

            items.add(new ParsedItem(externalId, url, title, summary, author, null, null, null, published));
        }

        return items;
    }

    private String extractSummary(SyndEntry entry) {
        if (entry.getDescription() != null && entry.getDescription().getValue() != null) {
            return entry.getDescription().getValue();
        }
        List<SyndContent> contents = entry.getContents();
        if (contents != null && !contents.isEmpty() && contents.getFirst().getValue() != null) {
            return contents.getFirst().getValue();
        }
        return "";
    }

    private Instant pickTimestamp(Date published, Date updated, Instant fallback) {
        Instant candidate = published != null ? published.toInstant() : (updated != null ? updated.toInstant() : fallback);
        // Clamp future-skewed timestamps slightly into now so feeds can't pin themselves forever at the top
        if (candidate.isAfter(fallback.plusSeconds(3600))) {
            return fallback;
        }
        return candidate;
    }

    private byte[] stripLeadingBomAndWhitespace(byte[] body) {
        if (body.length == 0) {
            return body;
        }
        int start = 0;
        if (body.length >= 3 && (body[0] & 0xFF) == 0xEF && (body[1] & 0xFF) == 0xBB && (body[2] & 0xFF) == 0xBF) {
            start = 3;
        }
        while (start < body.length && Character.isWhitespace(body[start])) {
            start++;
        }
        if (start == 0) {
            return body;
        }
        String trimmed = new String(body, start, body.length - start, StandardCharsets.UTF_8);
        return trimmed.getBytes(StandardCharsets.UTF_8);
    }
}
