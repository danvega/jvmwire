package dev.jvmwire.web;

import dev.jvmwire.config.AppProperties;
import dev.jvmwire.domain.ArticleView;
import dev.jvmwire.domain.FeedHealth;
import dev.jvmwire.domain.StoryClusterView;
import dev.jvmwire.domain.Topic;
import dev.jvmwire.events.LiveUpdateHub;
import dev.jvmwire.ingest.IngestionService;
import dev.jvmwire.service.NewsService;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

@Controller
public class HomeController {

    private final NewsService newsService;
    private final IngestionService ingestionService;
    private final LiveUpdateHub liveUpdateHub;
    private final AppProperties properties;

    public HomeController(
            NewsService newsService,
            IngestionService ingestionService,
            LiveUpdateHub liveUpdateHub,
            AppProperties properties
    ) {
        this.newsService = newsService;
        this.ingestionService = ingestionService;
        this.liveUpdateHub = liveUpdateHub;
        this.properties = properties;
    }

    @GetMapping("/")
    public String home(
            @RequestParam(required = false) String topic,
            @RequestParam(required = false) String q,
            Model model
    ) {
        Optional<Topic> activeTopic = Topic.fromParam(topic);
        String query = q == null ? "" : q.trim();
        boolean filteredView = activeTopic.isPresent() || !query.isEmpty();

        NewsService.FrontPage fp = newsService.loadFrontPage();
        List<ArticleView> filteredArticles = filteredView
                ? newsService.search(query, activeTopic.orElse(null), null, 45)
                : List.of();

        model.addAttribute("activeNav", activeTopic.map(Topic::slug).orElse(query.isEmpty() ? "all" : "search"));
        model.addAttribute("mastheadDate", TimeFormatter.mastheadDate(Instant.now()));
        model.addAttribute("lastSyncClock", TimeFormatter.clockUtc(fp.lastSyncAt()));
        model.addAttribute("lastSyncRelative", TimeFormatter.relative(fp.lastSyncAt(), Instant.now()));
        model.addAttribute("connectedClients", liveUpdateHub.connectedClients());
        model.addAttribute("frontPage", fp);
        model.addAttribute("filteredView", filteredView);
        model.addAttribute("activeTopic", activeTopic.orElse(null));
        model.addAttribute("query", query);
        model.addAttribute("filteredArticles", filteredArticles);
        return "home";
    }

    @GetMapping("/story/{id}")
    public String story(@PathVariable long id, Model model) {
        StoryClusterView cluster = newsService.getStoryOrCluster(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Story not found"));
        model.addAttribute("activeNav", cluster.lead().primaryTopic().slug());
        model.addAttribute("mastheadDate", TimeFormatter.mastheadDate(Instant.now()));
        model.addAttribute("cluster", cluster);
        return "story";
    }

    @GetMapping("/sources")
    public String sources(Model model) {
        List<FeedHealth> feeds = newsService.listFeedHealth();
        long healthyCount = feeds.stream().filter(f -> "LIVE".equals(f.statusLabel())).count();
        long articleTotal = feeds.stream().mapToLong(FeedHealth::articleCount).sum();

        model.addAttribute("activeNav", "sources");
        model.addAttribute("mastheadDate", TimeFormatter.mastheadDate(Instant.now()));
        model.addAttribute("feeds", feeds);
        model.addAttribute("healthyCount", healthyCount);
        model.addAttribute("articleTotal", articleTotal);
        return "sources";
    }

    @PostMapping("/sources/refresh")
    public String refreshSources() {
        ingestionService.runCycle(true);
        return "redirect:/admin/sources";
    }

    @GetMapping("/agents")
    public String agents(Model model) {
        String baseUrl = properties.siteUrl().replaceAll("/+$", "");
        model.addAttribute("activeNav", "agents");
        model.addAttribute("mastheadDate", TimeFormatter.mastheadDate(Instant.now()));
        model.addAttribute("mcpEndpoint", baseUrl + "/mcp");
        model.addAttribute("siteUrl", baseUrl);
        return "agents";
    }

    @GetMapping("/privacy")
    public String privacy(Model model) {
        model.addAttribute("activeNav", "privacy");
        model.addAttribute("mastheadDate", TimeFormatter.mastheadDate(Instant.now()));
        return "privacy";
    }
}
