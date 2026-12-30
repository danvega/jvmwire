package dev.jvmwire.ingest;

import dev.jvmwire.config.AppProperties;
import dev.jvmwire.domain.Article;
import dev.jvmwire.domain.ArticleView;
import dev.jvmwire.domain.Source;
import dev.jvmwire.domain.SourceType;
import dev.jvmwire.events.NewArticlesEvent;
import dev.jvmwire.persistence.ArticleRepository;
import dev.jvmwire.persistence.IngestRunRepository;
import dev.jvmwire.persistence.SourceRepository;
import dev.jvmwire.service.NewsService;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicBoolean;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

@Service
public class IngestionService {

    private static final Logger log = LoggerFactory.getLogger(IngestionService.class);

    private final SourceRepository sourceRepository;
    private final ArticleRepository articleRepository;
    private final IngestRunRepository ingestRunRepository;
    private final FeedFetcher feedFetcher;
    private final RssAtomParser rssAtomParser;
    private final HackerNewsFetcher hackerNewsFetcher;
    private final dev.jvmwire.tracker.TrackerService trackers;
    private final ArticleClassifier classifier;
    private final StoryClusterer clusterer;
    private final NewsService newsService;
    private final ApplicationEventPublisher eventPublisher;
    private final AppProperties properties;
    private final AtomicBoolean running = new AtomicBoolean(false);

    public IngestionService(
            SourceRepository sourceRepository,
            ArticleRepository articleRepository,
            IngestRunRepository ingestRunRepository,
            FeedFetcher feedFetcher,
            RssAtomParser rssAtomParser,
            HackerNewsFetcher hackerNewsFetcher,
            dev.jvmwire.tracker.TrackerService trackers,
            ArticleClassifier classifier,
            StoryClusterer clusterer,
            NewsService newsService,
            ApplicationEventPublisher eventPublisher,
            AppProperties properties
    ) {
        this.sourceRepository = sourceRepository;
        this.articleRepository = articleRepository;
        this.ingestRunRepository = ingestRunRepository;
        this.feedFetcher = feedFetcher;
        this.rssAtomParser = rssAtomParser;
        this.hackerNewsFetcher = hackerNewsFetcher;
        this.trackers = trackers;
        this.classifier = classifier;
        this.clusterer = clusterer;
        this.newsService = newsService;
        this.eventPublisher = eventPublisher;
        this.properties = properties;
    }

    public record CycleSummary(int sourcesChecked, int newArticles, int failures, long durationMs) {}

    @Scheduled(
            initialDelayString = "${jvmwire.ingest.initial-delay:3s}",
            fixedDelayString = "${jvmwire.ingest.interval:5m}"
    )
    public void scheduledIngest() {
        if (!properties.ingest().enabled()) {
            return;
        }
        runCycle(false);
    }

    public CycleSummary runCycle(boolean force) {
        if (!running.compareAndSet(false, true)) {
            log.info("Ingestion cycle already in progress, skipping");
            return new CycleSummary(0, 0, 0, 0);
        }
        long startNanos = System.nanoTime();
        List<Article> insertedAll = new CopyOnWriteArrayList<>();
        int[] failures = {0};
        int checked = 0;

        try {
            Instant now = Instant.now();
            List<Source> due = sourceRepository.findAllEnabled().stream()
                    .filter(s -> force || isDue(s, now))
                    .toList();
            checked = due.size();
            if (due.isEmpty()) {
                return new CycleSummary(0, 0, 0, 0);
            }

            log.info("Starting ingestion cycle for {} sources (force={})", due.size(), force);
            Semaphore limiter = new Semaphore(Math.max(1, properties.ingest().maxConcurrency()));

            try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
                List<java.util.concurrent.Future<?>> futures = new ArrayList<>();
                for (Source source : due) {
                    futures.add(executor.submit(() -> {
                        try {
                            limiter.acquire();
                            try {
                                List<Article> inserted = ingestSource(source, force);
                                insertedAll.addAll(inserted);
                            } finally {
                                limiter.release();
                            }
                        } catch (InterruptedException e) {
                            Thread.currentThread().interrupt();
                        } catch (Exception e) {
                            synchronized (failures) {
                                failures[0]++;
                            }
                        }
                    }));
                }
                for (var future : futures) {
                    try {
                        future.get();
                    } catch (Exception ignored) {
                    }
                }
            }

            if (!insertedAll.isEmpty()) {
                clusterArticles(insertedAll);
                List<ArticleView> views = insertedAll.stream()
                        .sorted(Comparator.comparing(Article::publishedAt).reversed())
                        .map(a -> newsService.toView(a, 0, Instant.now()))
                        .toList();
                eventPublisher.publishEvent(new NewArticlesEvent(views));
            }
        } finally {
            running.set(false);
        }

        long durationMs = (System.nanoTime() - startNanos) / 1_000_000L;
        log.info("Ingestion cycle done: checked={}, inserted={}, failures={}, {}ms",
                checked, insertedAll.size(), failures[0], durationMs);
        return new CycleSummary(checked, insertedAll.size(), failures[0], durationMs);
    }

    static boolean keepRelease(String slug, String title) {
        if (java.util.Set.of("spring-boot-releases", "spring-framework-releases", "spring-ai-releases",
                "langchain4j-releases", "mcp-spec-releases", "mcp-java-sdk-releases", "spring-modulith-releases",
                "jakarta-agentic-ai-releases")
                .contains(slug)) return true;
        String t = title.toLowerCase(java.util.Locale.ROOT);
        if (t.contains("snapshot") || t.contains("nightly") || t.contains("archive/") || t.contains("-dev-")) return false;
        return !t.matches(".*[.-](?:m|rc|cr|alpha|beta|eap)\\d*\\b.*");
    }

    private String formatDisplayTitle(Source source, String rawTitle, ArticleClassifier.Classification c) {
        if (source.sourceType() == SourceType.GITHUB_RELEASE && TextSanitizer.isBareVersionTitle(rawTitle)) {
            String project = c.releaseProject() != null ? c.releaseProject() : source.name().replace(" Releases", "");
            String ver = c.releaseVersion() != null ? c.releaseVersion() : rawTitle.trim();
            return project + " " + ver + " Released";
        }
        if (source.sourceType() == SourceType.GITHUB_RELEASE && c.releaseVersion() != null
                && rawTitle.matches("(?i)(?:release |netty-|jackson-databind-)" + java.util.regex.Pattern.quote(c.releaseVersion())))
            return c.releaseProject() + " " + c.releaseVersion() + " Released";
        return rawTitle;
    }

    private boolean isDue(Source source, Instant now) {
        if (source.lastFetchedAt() == null) {
            return true;
        }
        int backoffMultiplier = Math.min(6, 1 + source.consecutiveFailures());
        Duration dueAfter = Duration.ofMinutes((long) source.fetchIntervalMinutes() * backoffMultiplier);
        return Duration.between(source.lastFetchedAt(), now).compareTo(dueAfter) >= 0;
    }

    private List<Article> ingestSource(Source source, boolean force) throws Exception {
        Instant startedAt = Instant.now();
        long t0 = System.nanoTime();
        List<Article> inserted = new ArrayList<>();

        try {
            List<RssAtomParser.ParsedItem> items;
            int httpStatus = 200;
            String etag = null;
            String lastModified = null;

            if (source.sourceType() == SourceType.HN_ALGOLIA) {
                items = hackerNewsFetcher.fetchRecent();
            } else {
                FeedFetcher.FetchResult result = feedFetcher.fetch(source, !force);
                httpStatus = result.statusCode();
                etag = result.etag();
                lastModified = result.lastModified();
                if (result.notModified()) {
                    int latency = (int) ((System.nanoTime() - t0) / 1_000_000L);
                    sourceRepository.recordNotModified(source, latency);
                    ingestRunRepository.record(source.id(), startedAt, Instant.now(), "NOT_MODIFIED", 304, 0, 0, latency, null);
                    return List.of();
                }
                items = switch (source.sourceType()) {
                    case DEV -> trackers.devArticles(result.body());
                    case TRACKER -> trackers.refresh(source.slug(), result.body());
                    default -> {
                        int max = source.slug().equals("spring-advisories") ? 500 : properties.ingest().maxItemsPerFeed();
                        var parsed = rssAtomParser.parse(result.body(), max);
                        if (source.slug().equals("spring-advisories")) {
                            trackers.spring(parsed);
                            yield List.of();
                        }
                        yield parsed;
                    }
                };
            }

            for (RssAtomParser.ParsedItem item : items) {
                String canonical = TextSanitizer.canonicalizeUrl(item.url());
                if (canonical == null) continue;
                if (source.sourceType() == SourceType.GITHUB_RELEASE && !keepRelease(source.slug(), item.title())) continue;
                if (articleRepository.existsByCanonicalUrl(canonical)) {
                    if ((source.sourceType() == SourceType.HN_ALGOLIA || source.sourceType() == SourceType.DEV) && item.commentsUrl() != null)
                        articleRepository.attachDiscussion(canonical, item.commentsUrl(), item.points());
                    continue;
                }
                ArticleClassifier.Classification c = classifier.classify(source, item.title(), item.summary(), item.points());
                String displayTitle = formatDisplayTitle(source, item.title(), c);
                Optional<Article> saved = articleRepository.insertIfNew(new ArticleRepository.NewArticleRecord(
                        source.id(),
                        null,
                        item.externalId(),
                        canonical,
                        item.url(),
                        displayTitle,
                        item.summary(),
                        item.author(),
                        item.imageUrl(),
                        c.primaryTopic(),
                        c.topics(),
                        c.releaseProject(),
                        c.releaseVersion(),
                        c.release(),
                        item.points(),
                        item.commentsUrl(),
                        c.importanceScore(),
                        item.publishedAt()
                ));
                saved.ifPresent(inserted::add);
            }

            int latency = (int) ((System.nanoTime() - t0) / 1_000_000L);
            sourceRepository.recordSuccess(source, etag, lastModified, latency);
            ingestRunRepository.record(source.id(), startedAt, Instant.now(), "OK", httpStatus, items.size(), inserted.size(), latency, null);
            log.debug("Source {} OK: seen={}, inserted={}, {}ms", source.slug(), items.size(), inserted.size(), latency);
            return inserted;
        } catch (Exception e) {
            int latency = (int) ((System.nanoTime() - t0) / 1_000_000L);
            String msg = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
            sourceRepository.recordFailure(source, msg, latency);
            ingestRunRepository.record(source.id(), startedAt, Instant.now(), "ERROR", null, 0, 0, latency, msg);
            log.warn("Source {} failed ({}ms): {}", source.slug(), latency, msg);
            throw e;
        }
    }

    private void clusterArticles(List<Article> newlyInserted) {
        List<Article> candidates = new ArrayList<>(
                articleRepository.findRecentCandidatesForClustering(Instant.now().minus(Duration.ofDays(5)), 200)
        );
        for (Article article : newlyInserted) {
            if (article.clusterId() != null) {
                continue;
            }
            Optional<Article> matchOpt = clusterer.findMatchingArticle(article, candidates);
            if (matchOpt.isEmpty()) {
                continue;
            }
            Article match = matchOpt.get();
            long clusterId;
            if (match.clusterId() != null) {
                clusterId = match.clusterId();
            } else {
                String clusterTitle = match.importanceScore() >= article.importanceScore() ? match.title() : article.title();
                clusterId = articleRepository.createCluster(
                        clusterTitle,
                        match.primaryTopic(),
                        Math.max(match.importanceScore(), article.importanceScore()),
                        match.publishedAt()
                );
                if (clusterId <= 0) {
                    continue;
                }
                articleRepository.assignToCluster(match.id(), clusterId);
            }
            articleRepository.assignToCluster(article.id(), clusterId);
            articleRepository.refreshClusterStats(clusterId);
        }
    }
}
