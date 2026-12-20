package dev.jvmwire.web;

import dev.jvmwire.domain.ArticleView;
import dev.jvmwire.domain.Topic;
import dev.jvmwire.events.LiveUpdateHub;
import dev.jvmwire.service.NewsService;
import java.time.Instant;
import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
public class LiveEventsController {

    private final LiveUpdateHub liveUpdateHub;
    private final NewsService newsService;

    public LiveEventsController(LiveUpdateHub liveUpdateHub, NewsService newsService) {
        this.liveUpdateHub = liveUpdateHub;
        this.newsService = newsService;
    }

    @GetMapping(value = "/events/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(@RequestHeader(value = "Last-Event-ID", required = false) String lastEventId) {
        return liveUpdateHub.subscribe(lastEventId);
    }

    @GetMapping("/api/articles")
    public List<ArticleView> articles(
            @RequestParam(required = false) String topic,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String since,
            @RequestParam(defaultValue = "25") int limit
    ) {
        Topic parsedTopic = Topic.fromParam(topic).orElse(null);
        Instant sinceInstant = null;
        if (since != null && !since.isBlank()) {
            try {
                sinceInstant = Instant.parse(since.trim());
            } catch (Exception ignored) {
            }
        }
        int capped = Math.max(1, Math.min(limit, 100));
        if (q != null && !q.isBlank()) {
            return newsService.search(q, parsedTopic, sinceInstant, capped);
        }
        return newsService.getLatest(parsedTopic, sinceInstant, capped);
    }
}
