package dev.jvmwire.web;

import dev.jvmwire.domain.ArticleView;
import dev.jvmwire.domain.Topic;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/** Social crawlers read the server response without running the theme picker. */
public record SocialCard(String path, String image, String description, String type) {
    private static final String ORIGIN = "https://jvmwire.dev";
    public static final String HOME_DESCRIPTION =
            "Follow Java, Spring and AI news in one live feed. Track JVM releases, security advisories, JDK builds and community discussions.";

    public static SocialCard section(String path) {
        return switch (path) {
            case "/security" -> new SocialCard(path, "security",
                    "Check recent Java runtime and Maven vulnerabilities, affected versions, available fixes and known exploitation.", "website");
            case "/jdk" -> new SocialCard(path, "jdk",
                    "Follow Oracle JDK releases, long-term support updates and early OpenJDK builds.", "website");
            case "/jeps" -> new SocialCard(path, "jeps",
                    "Search JDK Enhancement Proposals by number, title or target release and follow status changes.", "website");
            case "/champions" -> new SocialCard(path, "champions",
                    "Meet Java Champions around the world. Browse profiles, nomination years and recent writing.", "website");
            case "/community" -> new SocialCard(path, "community",
                    "Find JVM stories on DEV and Hacker News, join the discussions and explore Java communities on Reddit.", "website");
            case "/agents" -> new SocialCard(path, "agents",
                    "Connect an AI assistant to JVM Wire over MCP to search news, releases, advisories and JDK proposals.", "website");
            case "/?topic=release" -> new SocialCard(path, "release",
                    "Follow the latest releases of Java, Spring, Kotlin, Quarkus, Gradle and other JVM projects.", "website");
            case "/sources" -> new SocialCard(path, "home",
                    "Browse the publications, projects and community feeds behind JVM Wire and see when each last updated.", "website");
            case "/privacy" -> new SocialCard(path, "home",
                    "What JVM Wire collects with Google Analytics, why, and how to opt out.", "website");
            case "/sources/suggest" -> new SocialCard(path, "home",
                    "Suggest a Java, Spring or AI publication, release feed or community source for JVM Wire.", "website");
            default -> new SocialCard(path, "home", HOME_DESCRIPTION, "website");
        };
    }

    public static SocialCard tracker(TrackerController.Board board) {
        var card = section(board.path());
        if (board.query().isEmpty() && board.filter().isEmpty() && board.page() == 1) return card;
        return new SocialCard(board.link(board.page()), card.image, card.description, "website");
    }

    public static SocialCard front(Topic topic, String query) {
        String path = topic == null ? "/" : "/?topic=" + topic.slug();
        var card = section(path);
        if (query == null || query.isBlank()) return card;
        String encoded = URLEncoder.encode(query, StandardCharsets.UTF_8);
        return new SocialCard(path + (topic == null ? "?" : "&") + "q=" + encoded, card.image, card.description, "website");
    }

    public static SocialCard story(ArticleView lead) {
        String summary = lead.summary();
        if (summary == null || summary.isBlank()) summary = "Read coverage from " + lead.sourceName() + " on JVM Wire.";
        else if (summary.length() > 190) summary = summary.substring(0, 187).stripTrailing() + "...";
        String image = switch (lead.primaryTopic()) {
            case SECURITY -> "security";
            case RELEASE -> "release";
            default -> "home";
        };
        return new SocialCard("/story/" + lead.id(), image, summary, "article");
    }

    public String url() { return ORIGIN + path; }
    public String imageUrl() { return ORIGIN + "/social/" + image + "-v1.png"; }
    public String alt() {
        return switch (image) {
            case "security" -> "JVM Wire Security Radar, with a pink sun behind a wireframe shield.";
            case "jdk" -> "JVM Wire JDK Tracker for Java releases, LTS updates and early builds.";
            case "jeps" -> "JVM Wire JDK Enhancement Proposals, from drafts to release targets.";
            case "champions" -> "JVM Wire Java Champions directory, profiles and articles.";
            case "community" -> "JVM Wire Community featuring DEV, Hacker News and Reddit.";
            case "agents" -> "JVM Wire MCP tools and resources for AI agents.";
            case "release" -> "JVM Wire Release Radar for Java, Spring and frameworks.";
            default -> "JVM Wire. Java, Spring and AI news in one live feed, with a pink sun and flowing wire waves.";
        };
    }
}
