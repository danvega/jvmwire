package dev.jvmwire.web;

import dev.jvmwire.tracker.TrackerService;
import dev.jvmwire.tracker.TrackerService.*;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class TrackerController {
    private final TrackerService trackers;

    public TrackerController(TrackerService trackers) {
        this.trackers = trackers;
    }

    public record Board(String path, String title, String hint, String query, String filter, List<String> choices,
                        int total, int page, int pages, List<Sync> sources) {
        public String link(int number) {
            return path + "?q=" + URLEncoder.encode(query, StandardCharsets.UTF_8)
                    + "&filter=" + URLEncoder.encode(filter, StandardCharsets.UTF_8) + "&page=" + number;
        }
    }

    private static final int PAGE_SIZE = 24;

    @GetMapping({"/security", "/jdk", "/jeps", "/champions", "/community"})
    public String tracker(HttpServletRequest request, Model model,
            @RequestParam(defaultValue = "") String q, @RequestParam(defaultValue = "") String filter,
            @RequestParam(defaultValue = "1") int page) {
        String path = request.getServletPath();
        String title, hint;
        List<String> choices, feeds;
        List<? extends Entry> records;
        switch (path) {
            case "/security" -> {
                title = "Security Radar";
                hint = "CVE, package or project";
                choices = List.of("Critical", "High", "Medium", "Low", "Unknown", "Known exploited", "Maven", "Runtime");
                feeds = List.of("maven-advisories", "nvd-openjdk", "nvd-java", "kev", "spring-advisories");
                records = trackers.security();
            }
            case "/jdk" -> {
                title = "JDK Tracker";
                hint = "Version or release type";
                choices = List.of("Oracle releases", "LTS", "Critical patch update", "Feature release", "Early builds");
                feeds = List.of("oracle-jdk-releases", "openjdk-builds");
                records = trackers.jdks();
            }
            case "/jeps" -> {
                title = "JDK Enhancement Proposals";
                hint = "JEP number, title or JDK";
                var proposals = trackers.jeps();
                choices = java.util.stream.Stream.concat(java.util.stream.Stream.of("Changed"),
                        proposals.stream().map(Jep::status).distinct().sorted()).toList();
                feeds = List.of("jep-index");
                records = proposals;
            }
            case "/champions" -> {
                title = "Java Champions";
                hint = "Name, country or year";
                var directory = trackers.champions();
                choices = directory.stream().map(Champion::year).distinct().toList();
                feeds = List.of("java-champions");
                records = directory;
            }
            default -> {
                title = "Community";
                hint = "Story, author or source";
                choices = List.of("Hacker News", "DEV");
                feeds = List.of("hn-jvm-wire", "dev-java", "dev-springboot", "dev-jvm", "dev-springai", "dev-kotlin", "dev-quarkus");
                records = trackers.discussions();
            }
        }
        q = q.substring(0, Math.min(100, q.length())).strip();
        if (!choices.contains(filter)) filter = "";
        var hits = TrackerService.search(records, q, filter);
        int pages = Math.max(1, (hits.size() + PAGE_SIZE - 1) / PAGE_SIZE);
        page = Math.clamp(page, 1, pages);
        int start = (page - 1) * PAGE_SIZE;
        var results = hits.subList(start, Math.min(hits.size(), start + PAGE_SIZE));
        model.addAttribute("board", new Board(path, title, hint, q, filter, choices, hits.size(), page, pages, trackers.status(feeds)));
        model.addAttribute("entries", results);
        model.addAttribute("stories", hits.size() == 1 && hits.getFirst() instanceof Champion c
                ? trackers.storiesBy(c.name()) : List.of());
        model.addAttribute("activeNav", switch (path) {
            case "/jeps" -> "jdk";
            case "/champions" -> "community";
            default -> path.substring(1);
        });
        model.addAttribute("mastheadDate", TimeFormatter.mastheadDate(Instant.now()));
        return "tracker";
    }
}
