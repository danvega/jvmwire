package dev.jvmwire.web;

import dev.jvmwire.domain.Topic;
import dev.jvmwire.persistence.ArticleRepository.SitemapStory;
import dev.jvmwire.service.NewsService;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Tells search engines which pages to crawl. Only indexable pages are listed. */
@RestController
public class SitemapController {

    private static final String ORIGIN = "https://jvmwire.dev";
    static final Duration STORY_WINDOW = Duration.ofDays(90);
    static final int MAX_STORIES = 5000;

    private static final List<String> SECTIONS = List.of(
            "/security", "/jdk", "/jeps", "/champions", "/community", "/sources", "/agents", "/privacy");

    private static final CacheControl ONE_HOUR = CacheControl.maxAge(1, TimeUnit.HOURS).cachePublic();

    private final NewsService newsService;

    public SitemapController(NewsService newsService) {
        this.newsService = newsService;
    }

    @GetMapping(value = "/robots.txt", produces = MediaType.TEXT_PLAIN_VALUE)
    public ResponseEntity<String> robots() {
        String body = """
                User-agent: *
                Disallow: /admin
                Disallow: /events/

                Sitemap: %s/sitemap.xml
                """.formatted(ORIGIN);
        return ResponseEntity.ok().cacheControl(ONE_HOUR).body(body);
    }

    @GetMapping(value = "/sitemap.xml", produces = MediaType.APPLICATION_XML_VALUE)
    public ResponseEntity<String> sitemap() {
        List<SitemapStory> stories = newsService.getSitemapStories(Instant.now().minus(STORY_WINDOW), MAX_STORIES);
        Instant newest = stories.isEmpty() ? null : stories.getFirst().lastModified();

        StringBuilder xml = new StringBuilder();
        xml.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        xml.append("<urlset xmlns=\"http://www.sitemaps.org/schemas/sitemap/0.9\">\n");
        url(xml, "/", newest);
        for (Topic topic : Topic.values()) {
            url(xml, "/?topic=" + topic.slug(), newest);
        }
        for (String section : SECTIONS) {
            url(xml, section, null);
        }
        for (SitemapStory story : stories) {
            url(xml, "/story/" + story.id(), story.lastModified());
        }
        xml.append("</urlset>\n");
        return ResponseEntity.ok().cacheControl(ONE_HOUR).body(xml.toString());
    }

    private static void url(StringBuilder xml, String path, Instant lastModified) {
        xml.append("<url><loc>").append(ORIGIN).append(path).append("</loc>");
        if (lastModified != null) {
            xml.append("<lastmod>").append(lastModified.truncatedTo(ChronoUnit.SECONDS)).append("</lastmod>");
        }
        xml.append("</url>\n");
    }
}
