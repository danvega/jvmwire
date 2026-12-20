package dev.jvmwire.ingest;

import dev.jvmwire.domain.Article;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import org.springframework.stereotype.Component;

@Component
public class StoryClusterer {

    private static final double SIMILARITY_THRESHOLD = 0.50;
    private static final int MIN_SHARED_TOKENS = 3;

    private static final Set<String> STOP_WORDS = Set.of(
            "a", "an", "the", "and", "or", "but", "in", "on", "at", "to", "for", "of", "with", "by",
            "from", "as", "is", "was", "are", "were", "be", "been", "being", "it", "its", "this", "that",
            "these", "those", "how", "what", "why", "when", "where", "who", "new", "now", "into", "over",
            "about", "after", "before", "using", "use", "your", "our", "more", "most", "out", "up", "all",
            "can", "will", "just", "you", "we", "they", "available", "announcing", "introducing", "released",
            "release", "post", "blog", "part", "guide", "tutorial", "deep", "dive"
    );

    public Optional<Article> findMatchingArticle(Article candidate, List<Article> recentArticles) {
        Set<String> candidateTokens = tokenize(candidate.title());
        if (candidateTokens.size() < MIN_SHARED_TOKENS) {
            return Optional.empty();
        }

        Article bestMatch = null;
        double bestScore = 0.0;

        for (Article existing : recentArticles) {
            if (existing.id() == candidate.id()) {
                continue;
            }
            // Don't cluster two distinct releases from the exact same release feed
            if (existing.sourceId() == candidate.sourceId() && candidate.release()) {
                continue;
            }
            Set<String> existingTokens = tokenize(existing.title());
            if (existingTokens.size() < MIN_SHARED_TOKENS) {
                continue;
            }
            int intersection = 0;
            for (String token : candidateTokens) {
                if (existingTokens.contains(token)) {
                    intersection++;
                }
            }
            if (intersection < MIN_SHARED_TOKENS) {
                continue;
            }
            int union = candidateTokens.size() + existingTokens.size() - intersection;
            double jaccard = (double) intersection / union;
            if (jaccard >= SIMILARITY_THRESHOLD && jaccard > bestScore) {
                bestScore = jaccard;
                bestMatch = existing;
            }
        }
        return Optional.ofNullable(bestMatch);
    }

    public Set<String> tokenize(String title) {
        Set<String> tokens = new HashSet<>();
        if (title == null || title.isBlank()) {
            return tokens;
        }
        String[] parts = title.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9.+-]+", " ")
                .trim()
                .split("\\s+");
        for (String part : parts) {
            String cleaned = part.replaceAll("^\\.+|\\.+$", "");
            if (cleaned.length() >= 2 && !STOP_WORDS.contains(cleaned)) {
                tokens.add(cleaned);
            }
        }
        return tokens;
    }
}
