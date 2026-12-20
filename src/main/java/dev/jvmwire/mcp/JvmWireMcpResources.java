package dev.jvmwire.mcp;

import dev.jvmwire.domain.ArticleView;
import dev.jvmwire.service.NewsService;
import java.util.List;
import org.springframework.ai.mcp.annotation.McpResource;
import org.springframework.stereotype.Service;

@Service
public class JvmWireMcpResources {

    private final NewsService newsService;

    public JvmWireMcpResources(NewsService newsService) {
        this.newsService = newsService;
    }

    @McpResource(
            uri = "news://brief/today",
            name = "today-brief",
            title = "JVM Wire Daily Briefing",
            description = "Curated markdown briefing covering the top Java, Spring, AI, and MCP news from the last 24 hours.",
            mimeType = "text/markdown"
    )
    public String dailyBrief() {
        return newsService.buildDailyBriefMarkdown();
    }

    @McpResource(
            uri = "news://releases/latest",
            name = "latest-releases",
            title = "JVM Wire Release Radar",
            description = "Markdown list of the newest tracked releases across Spring, Java, LangChain4j, and MCP.",
            mimeType = "text/markdown"
    )
    public String latestReleases() {
        List<ArticleView> releases = newsService.getReleases(null, null, 20);
        StringBuilder md = new StringBuilder("# JVM Wire — Latest Releases\n\n");
        if (releases.isEmpty()) {
            md.append("No releases ingested yet.\n");
            return md.toString();
        }
        for (ArticleView r : releases) {
            md.append("- **").append(r.title()).append("**");
            if (r.releaseProject() != null && r.releaseVersion() != null) {
                md.append(" `").append(r.releaseProject()).append(" ").append(r.releaseVersion()).append("`");
            }
            md.append(" — ").append(r.sourceName()).append(" (").append(r.relativeTime()).append(") — ").append(r.url()).append("\n");
        }
        return md.toString();
    }
}
