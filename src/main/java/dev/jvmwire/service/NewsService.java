package dev.jvmwire.service;

import dev.jvmwire.domain.Article;
import dev.jvmwire.domain.ArticleView;
import dev.jvmwire.domain.FeedHealth;
import dev.jvmwire.domain.Source;
import dev.jvmwire.domain.StoryClusterView;
import dev.jvmwire.domain.Topic;
import dev.jvmwire.persistence.ArticleRepository;
import dev.jvmwire.persistence.SourceRepository;
import dev.jvmwire.web.TimeFormatter;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Service;

@Service
public class NewsService {

    private final ArticleRepository articleRepository;
    private final SourceRepository sourceRepository;

    public NewsService(ArticleRepository articleRepository, SourceRepository sourceRepository) {
        this.articleRepository = articleRepository;
        this.sourceRepository = sourceRepository;
    }

    public ArticleView toView(Article a, int relatedCount, Instant now) {
        return new ArticleView(
                a.id(),
                a.sourceSlug(),
                a.sourceName(),
                TimeFormatter.extractDomain(a.url()),
                a.clusterId(),
                relatedCount,
                a.url(),
                a.title(),
                a.summary(),
                a.author(),
                a.primaryTopic(),
                a.topics(),
                a.releaseProject(),
                a.releaseVersion(),
                a.release(),
                a.points(),
                a.commentsUrl(),
                a.importanceScore(),
                a.publishedAt(),
                a.publishedAt().toString(),
                TimeFormatter.relative(a.publishedAt(), now),
                TimeFormatter.editorialDate(a.publishedAt())
        );
    }

    public List<ArticleView> toViews(List<Article> articles) {
        Instant now = Instant.now();
        List<Long> clusterIds = articles.stream()
                .map(Article::clusterId)
                .filter(id -> id != null)
                .distinct()
                .toList();
        Map<Long, Integer> clusterCounts = articleRepository.countByClusterIds(clusterIds);
        return articles.stream()
                .map(a -> {
                    int related = a.clusterId() == null ? 0 : Math.max(0, clusterCounts.getOrDefault(a.clusterId(), 1) - 1);
                    return toView(a, related, now);
                })
                .toList();
    }

    public record FrontPage(
            StoryClusterView lead,
            List<ArticleView> secondaryLeads,
            List<ArticleView> liveWire,
            List<ArticleView> releases,
            List<ArticleView> springStories,
            List<ArticleView> javaStories,
            List<ArticleView> aiStories,
            long totalArticles,
            long last24hCount,
            int healthySources,
            int totalSources,
            Instant lastSyncAt
    ) {}

    public FrontPage loadFrontPage() {
        Instant now = Instant.now();
        List<Article> top = articleRepository.findTopStories(now.minus(Duration.ofDays(10)), 50);
        if (top.isEmpty()) {
            top = articleRepository.findLatest(null, null, 50);
        }

        // Prefer full editorial / announcement stories over raw GitHub release-tag items for hero slots
        List<Article> editorialTop = new ArrayList<>();
        List<Article> otherTop = new ArrayList<>();
        for (Article a : top) {
            if (!"GITHUB_RELEASE".equals(sourceTypeHint(a)) && a.sourceSlug() != null && !a.sourceSlug().endsWith("-releases")) {
                editorialTop.add(a);
            } else {
                otherTop.add(a);
            }
        }
        List<Article> ranked = new ArrayList<>(editorialTop);
        ranked.addAll(otherTop);

        List<ArticleView> topViews = toViews(ranked);
        StoryClusterView lead = null;
        List<ArticleView> secondaryLeads = new ArrayList<>();
        java.util.Set<Long> usedArticleIds = new java.util.HashSet<>();
        java.util.Set<Long> usedClusterIds = new java.util.HashSet<>();

        if (!topViews.isEmpty()) {
            ArticleView leadArticle = topViews.getFirst();
            usedArticleIds.add(leadArticle.id());
            if (leadArticle.clusterId() != null) {
                usedClusterIds.add(leadArticle.clusterId());
            }
            List<ArticleView> related = List.of();
            if (leadArticle.clusterId() != null) {
                related = toViews(articleRepository.findByClusterId(leadArticle.clusterId()))
                        .stream()
                        .filter(a -> a.id() != leadArticle.id())
                        .limit(4)
                        .toList();
                related.forEach(r -> usedArticleIds.add(r.id()));
            }
            lead = new StoryClusterView(
                    leadArticle.clusterId() == null ? 0L : leadArticle.clusterId(),
                    leadArticle,
                    related
            );
            for (int i = 1; i < topViews.size() && secondaryLeads.size() < 4; i++) {
                ArticleView candidate = topViews.get(i);
                if (usedArticleIds.contains(candidate.id())) {
                    continue;
                }
                if (candidate.clusterId() != null && usedClusterIds.contains(candidate.clusterId())) {
                    continue;
                }
                secondaryLeads.add(candidate);
                usedArticleIds.add(candidate.id());
                if (candidate.clusterId() != null) {
                    usedClusterIds.add(candidate.clusterId());
                }
            }
        }

        List<ArticleView> liveWire = toViews(articleRepository.findLatest(null, null, 20));
        List<ArticleView> releases = toViews(articleRepository.findReleases(null, null, 8));

        // Deduplicate pillar columns by primaryTopic first, then fall back to topic tag, never repeating across columns
        java.util.Set<Long> pillarUsed = new java.util.HashSet<>(usedArticleIds);
        List<ArticleView> springStories = pickPillarStories(Topic.SPRING, pillarUsed, 6);
        List<ArticleView> javaStories = pickPillarStories(Topic.JAVA, pillarUsed, 6);
        List<ArticleView> aiStories = pickPillarStories(Topic.AI, pillarUsed, 6);

        List<FeedHealth> health = listFeedHealth();
        int healthy = (int) health.stream().filter(h -> "LIVE".equals(h.statusLabel())).count();
        Instant lastSync = health.stream()
                .map(FeedHealth::lastFetchedAt)
                .filter(t -> t != null)
                .max(Comparator.naturalOrder())
                .orElse(null);

        return new FrontPage(
                lead,
                secondaryLeads,
                liveWire,
                releases,
                springStories,
                javaStories,
                aiStories,
                articleRepository.totalCount(),
                articleRepository.countSince(now.minus(Duration.ofHours(24))),
                healthy,
                health.size(),
                lastSync
        );
    }

    private String sourceTypeHint(Article a) {
        return a.sourceSlug() != null && a.sourceSlug().endsWith("-releases") ? "GITHUB_RELEASE" : "OTHER";
    }

    private List<ArticleView> pickPillarStories(Topic topic, java.util.Set<Long> used, int count) {
        List<ArticleView> pool = toViews(articleRepository.findLatest(topic, null, 30));
        List<ArticleView> picked = new ArrayList<>(count);
        // First pass: exact primary topic match, not yet shown in another pillar or hero
        for (ArticleView a : pool) {
            if (picked.size() >= count) break;
            if (a.primaryTopic() == topic && used.add(a.id())) {
                picked.add(a);
            }
        }
        // Second pass: tagged match, still avoiding duplicates
        for (ArticleView a : pool) {
            if (picked.size() >= count) break;
            if (used.add(a.id())) {
                picked.add(a);
            }
        }
        return picked;
    }

    public List<ArticleView> getLatest(Topic topic, Instant since, int limit) {
        return toViews(articleRepository.findLatest(topic, since, limit));
    }

    public List<ArticleView> search(String query, Topic topic, Instant fromDate, int limit) {
        return toViews(articleRepository.search(query, topic, fromDate, limit));
    }

    public List<ArticleView> getReleases(String projectFilter, Instant since, int limit) {
        return toViews(articleRepository.findReleases(projectFilter, since, limit));
    }

    public List<ArticleRepository.SitemapStory> getSitemapStories(Instant since, int limit) {
        return articleRepository.findSitemapStories(since, limit);
    }

    public Optional<StoryClusterView> getStoryOrCluster(long id) {
        Optional<Article> maybeArticle = articleRepository.findById(id);
        if (maybeArticle.isEmpty()) {
            return Optional.empty();
        }
        Article anchor = maybeArticle.get();
        if (anchor.clusterId() == null) {
            return Optional.of(new StoryClusterView(0L, toView(anchor, 0, Instant.now()), List.of()));
        }
        List<ArticleView> members = toViews(articleRepository.findByClusterId(anchor.clusterId()));
        if (members.isEmpty()) {
            return Optional.of(new StoryClusterView(0L, toView(anchor, 0, Instant.now()), List.of()));
        }
        ArticleView lead = members.getFirst();
        List<ArticleView> related = members.stream().filter(m -> m.id() != lead.id()).toList();
        return Optional.of(new StoryClusterView(anchor.clusterId(), lead, related));
    }

    public Optional<StoryClusterView> getClusterById(long clusterId) {
        List<ArticleView> members = toViews(articleRepository.findByClusterId(clusterId));
        if (members.isEmpty()) {
            return Optional.empty();
        }
        ArticleView lead = members.getFirst();
        List<ArticleView> related = members.stream().filter(m -> m.id() != lead.id()).toList();
        return Optional.of(new StoryClusterView(clusterId, lead, related));
    }

    public List<FeedHealth> listFeedHealth() {
        Instant now = Instant.now();
        List<Source> sources = sourceRepository.findAll();
        Map<Long, Long> counts = new HashMap<>();
        for (SourceRepository.SourceArticleCount c : sourceRepository.countArticlesBySource()) {
            counts.put(c.sourceId(), c.count());
        }
        List<FeedHealth> result = new ArrayList<>(sources.size());
        for (Source s : sources) {
            String status;
            if (!s.enabled()) {
                status = "PAUSED";
            } else if (s.lastFetchedAt() == null) {
                status = "PENDING";
            } else if (s.consecutiveFailures() >= 3) {
                status = "DOWN";
            } else if (s.consecutiveFailures() > 0) {
                status = "RETRYING";
            } else {
                status = "LIVE";
            }
            result.add(new FeedHealth(
                    s.id(),
                    s.slug(),
                    s.name(),
                    s.siteUrl(),
                    s.url(),
                    s.sourceType(),
                    s.primaryTopic(),
                    s.trustWeight(),
                    s.fetchIntervalMinutes(),
                    s.enabled(),
                    s.lastFetchedAt(),
                    s.lastSuccessAt(),
                    s.lastError(),
                    s.consecutiveFailures(),
                    s.lastLatencyMs(),
                    counts.getOrDefault(s.id(), 0L),
                    status,
                    TimeFormatter.relative(s.lastFetchedAt(), now)
            ));
        }
        return result;
    }

    public String buildDailyBriefMarkdown() {
        Instant since = Instant.now().minus(Duration.ofHours(24));
        List<ArticleView> top = toViews(articleRepository.findTopStories(since, 15));
        if (top.isEmpty()) {
            top = toViews(articleRepository.findLatest(null, null, 15));
        }
        List<ArticleView> releases = toViews(articleRepository.findReleases(null, since, 10));

        Map<Topic, List<ArticleView>> grouped = new LinkedHashMap<>();
        for (ArticleView a : top) {
            grouped.computeIfAbsent(a.primaryTopic(), k -> new ArrayList<>()).add(a);
        }

        StringBuilder md = new StringBuilder();
        md.append("# JVM Wire — Daily Briefing (").append(TimeFormatter.mastheadDate(Instant.now())).append(")\n\n");
        md.append("Curated snapshot across Java, Spring, AI, and MCP.\n\n");

        if (!releases.isEmpty()) {
            md.append("## Release Radar\n");
            for (ArticleView r : releases) {
                md.append("- **").append(r.title()).append("** (").append(r.sourceName()).append(", ").append(r.relativeTime()).append(") — ").append(r.url()).append("\n");
            }
            md.append("\n");
        }

        for (Map.Entry<Topic, List<ArticleView>> entry : grouped.entrySet()) {
            md.append("## ").append(entry.getKey().label()).append("\n");
            for (ArticleView a : entry.getValue()) {
                md.append("- **").append(a.title()).append("** (").append(a.sourceName()).append(", ").append(a.relativeTime()).append(")\n");
                if (a.summary() != null && !a.summary().isBlank()) {
                    md.append("  ").append(a.summary()).append("\n");
                }
                md.append("  Link: ").append(a.url()).append("\n");
            }
            md.append("\n");
        }
        return md.toString();
    }
}
