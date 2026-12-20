package dev.jvmwire.web;

import dev.jvmwire.config.AppProperties;
import dev.jvmwire.domain.ArticleView;
import dev.jvmwire.domain.Topic;
import dev.jvmwire.service.NewsService;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class FeedController {

    private static final DateTimeFormatter RFC_1123 = DateTimeFormatter.RFC_1123_DATE_TIME.withZone(ZoneOffset.UTC);

    private final NewsService newsService;
    private final AppProperties properties;

    public FeedController(NewsService newsService, AppProperties properties) {
        this.newsService = newsService;
        this.properties = properties;
    }

    @GetMapping(value = "/rss.xml", produces = MediaType.APPLICATION_XML_VALUE)
    public String rss(@RequestParam(required = false) String topic) {
        Topic parsedTopic = Topic.fromParam(topic).orElse(null);
        List<ArticleView> items = newsService.getLatest(parsedTopic, null, 40);
        String baseUrl = properties.siteUrl().replaceAll("/+$", "");
        String channelTitle = parsedTopic == null ? "JVM Wire" : "JVM Wire — " + parsedTopic.label();

        StringBuilder xml = new StringBuilder();
        xml.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        xml.append("<rss version=\"2.0\"><channel>\n");
        xml.append("<title>").append(esc(channelTitle)).append("</title>\n");
        xml.append("<link>").append(esc(baseUrl)).append("</link>\n");
        xml.append("<description>Live curated news wire for Java, Spring, and AI.</description>\n");
        xml.append("<lastBuildDate>").append(RFC_1123.format(Instant.now())).append("</lastBuildDate>\n");

        for (ArticleView item : items) {
            xml.append("<item>\n");
            xml.append("<title>").append(esc(item.title())).append("</title>\n");
            xml.append("<link>").append(esc(item.url())).append("</link>\n");
            xml.append("<guid isPermaLink=\"false\">jvmwire-").append(item.id()).append("</guid>\n");
            xml.append("<pubDate>").append(RFC_1123.format(item.publishedAt())).append("</pubDate>\n");
            xml.append("<category>").append(esc(item.primaryTopic().label())).append("</category>\n");
            xml.append("<description>").append(esc("[" + item.sourceName() + "] " + item.summary())).append("</description>\n");
            xml.append("</item>\n");
        }
        xml.append("</channel></rss>\n");
        return xml.toString();
    }

    @GetMapping(value = "/atom.xml", produces = "application/atom+xml;charset=UTF-8")
    public String atom(@RequestParam(required = false) String topic) {
        Topic parsedTopic = Topic.fromParam(topic).orElse(null);
        List<ArticleView> items = newsService.getLatest(parsedTopic, null, 40);
        String baseUrl = properties.siteUrl().replaceAll("/+$", "");
        String feedTitle = parsedTopic == null ? "JVM Wire" : "JVM Wire — " + parsedTopic.label();
        Instant updated = items.isEmpty() ? Instant.now() : items.getFirst().publishedAt();

        StringBuilder xml = new StringBuilder();
        xml.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        xml.append("<feed xmlns=\"http://www.w3.org/2005/Atom\">\n");
        xml.append("<title>").append(esc(feedTitle)).append("</title>\n");
        xml.append("<id>").append(esc(baseUrl + "/atom.xml")).append("</id>\n");
        xml.append("<updated>").append(updated).append("</updated>\n");
        xml.append("<link href=\"").append(esc(baseUrl)).append("\"/>\n");
        xml.append("<link rel=\"self\" href=\"").append(esc(baseUrl + "/atom.xml")).append("\"/>\n");

        for (ArticleView item : items) {
            xml.append("<entry>\n");
            xml.append("<title>").append(esc(item.title())).append("</title>\n");
            xml.append("<id>urn:jvmwire:article:").append(item.id()).append("</id>\n");
            xml.append("<link href=\"").append(esc(item.url())).append("\"/>\n");
            xml.append("<updated>").append(item.publishedIso()).append("</updated>\n");
            xml.append("<author><name>").append(esc(item.sourceName())).append("</name></author>\n");
            xml.append("<summary>").append(esc(item.summary())).append("</summary>\n");
            xml.append("</entry>\n");
        }
        xml.append("</feed>\n");
        return xml.toString();
    }

    private String esc(String s) {
        if (s == null) {
            return "";
        }
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&apos;");
    }
}
