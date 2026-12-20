package dev.jvmwire;

import dev.jvmwire.config.AdminSecurity;
import dev.jvmwire.domain.ArticleView;
import dev.jvmwire.domain.Topic;
import dev.jvmwire.mcp.JvmWireMcpTools;
import dev.jvmwire.service.NewsService;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@SpringBootTest(classes = McpProtocolTest.App.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class McpProtocolTest {
    @Configuration
    @EnableAutoConfiguration(exclude = DataSourceAutoConfiguration.class)
    @ComponentScan(basePackageClasses = JvmWireMcpTools.class)
    @Import(AdminSecurity.class)
    static class App {}

    @MockitoBean NewsService news;
    @MockitoBean dev.jvmwire.tracker.TrackerService trackers;
    @LocalServerPort int port;
    private final HttpClient client = HttpClient.newHttpClient();
    private final JsonMapper json = new JsonMapper();

    private HttpRequest.Builder request() {
        return HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/mcp"))
                .header("Content-Type", "application/json")
                .header("Accept", "application/json, text/event-stream");
    }

    private JsonNode modern(String method, String name, String params) throws Exception {
        var builder = request().header("MCP-Protocol-Version", "2026-07-28").header("Mcp-Method", method);
        if (name != null) builder.header("Mcp-Name", name);
        var body = """
                {"jsonrpc":"2.0","id":1,"method":"%s","params":{%s"_meta":{
                  "io.modelcontextprotocol/protocolVersion":"2026-07-28",
                  "io.modelcontextprotocol/clientInfo":{"name":"wire-test","version":"1"},
                  "io.modelcontextprotocol/clientCapabilities":{}}}}
                """.formatted(method, params);
        var response = client.send(builder.POST(HttpRequest.BodyPublishers.ofString(body)).build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
        assertThat(response.headers().firstValue("Mcp-Session-Id")).isEmpty();
        var rpc = json.readTree(response.body());
        assertThat(rpc.has("error")).as(response.body()).isFalse();
        return rpc.get("result");
    }

    @Test
    void sessionlessDiscoveryAndCalls() throws Exception {
        assertThat(modern("server/discover", null, "").toString()).contains("2026-07-28", "jvm-wire");
        var tools = modern("tools/list", null, "").get("tools");
        assertThat(tools.size()).isEqualTo(10);
        for (var tool : tools) assertThat(tool.at("/annotations/readOnlyHint").asBoolean()).isTrue();
        when(trackers.jeps()).thenReturn(List.of(new dev.jvmwire.tracker.TrackerService.Jep(
                "444", "Virtual Threads", "Delivered", "21", "2023-09-19", "https://openjdk.org/jeps/444", "")));
        var proposal = modern("tools/call", "search_jeps",
                "\"name\":\"search_jeps\",\"arguments\":{\"query\":\"virtual\",\"filter\":\"Delivered\"},");
        assertThat(proposal.at("/content/0/text").asString()).contains("Virtual Threads", "444");
        var timestamp = Instant.parse("2026-12-19T12:00:00Z");
        var article = new ArticleView(1L, "wire", "Wire", "example.org", null, 0, "https://example.org/news",
                "A Java release", "Release notes", null, Topic.JAVA, List.of("java"), null, null, false,
                null, null, 0.0, timestamp, timestamp.toString(), "1h ago", "Today");
        when(news.getLatest(null, null, 15)).thenReturn(List.of(article));
        var latest = modern("tools/call", "get_latest_news", "\"name\":\"get_latest_news\",\"arguments\":{},");
        assertThat(latest.at("/structuredContent/items/0/title").asString()).isEqualTo(article.title());
        assertThat(latest.at("/structuredContent/latestCursor").asString()).isEqualTo(timestamp.toString());
        var missing = modern("tools/call", "get_story_cluster", "\"name\":\"get_story_cluster\",\"arguments\":{\"id\":1},");
        assertThat(missing.at("/structuredContent/found").asBoolean(true)).isFalse();
        assertThat(modern("resources/list", null, "").get("resources").size()).isEqualTo(2);
        when(news.buildDailyBriefMarkdown()).thenReturn("Today's news");
        var brief = modern("resources/read", "news://brief/today", "\"uri\":\"news://brief/today\",");
        assertThat(brief.at("/contents/0/text").asString()).isEqualTo("Today's news");
    }

    @Test
    void existingClientsCanStillInitializeAndUseTheirSession() throws Exception {
        var payload = """
                {"jsonrpc":"2.0","id":1,"method":"initialize","params":{"protocolVersion":"2025-11-25",
                  "capabilities":{},"clientInfo":{"name":"wire-test","version":"1"}}}
                """;
        var response = client.send(request().POST(HttpRequest.BodyPublishers.ofString(payload)).build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(response.body()).contains("2025-11-25");
        var session = response.headers().firstValue("Mcp-Session-Id").orElseThrow();
        for (String body : new String[]{
                "{\"jsonrpc\":\"2.0\",\"method\":\"notifications/initialized\"}",
                "{\"jsonrpc\":\"2.0\",\"id\":2,\"method\":\"tools/list\",\"params\":{}}"}) {
            var result = client.send(request().header("Mcp-Session-Id", session)
                    .header("MCP-Protocol-Version", "2025-11-25")
                    .POST(HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString());
            assertThat(result.statusCode()).isBetween(200, 202);
            if (body.contains("tools/list")) assertThat(result.body()).contains("get_latest_news", "search_news");
        }
    }
}
