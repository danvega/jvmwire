package dev.jvmwire.mcp;

import io.modelcontextprotocol.json.McpJsonDefaults;
import io.modelcontextprotocol.json.jackson3.JacksonMcpJsonMapper;
import io.modelcontextprotocol.modern.McpSchema.CacheScope;
import io.modelcontextprotocol.modern.McpSchema.Implementation;
import io.modelcontextprotocol.modern.server.McpServer;
import io.modelcontextprotocol.modern.server.feature.ResourcesFeature;
import io.modelcontextprotocol.modern.server.feature.ToolsFeature;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import org.springframework.ai.mcp.annotation.provider.resource.SyncModernMcpResourceProvider;
import org.springframework.ai.mcp.annotation.provider.tool.SyncModernMcpToolProvider;
import org.springframework.ai.mcp.modern.InMemorySyncResourceRepository;
import org.springframework.ai.mcp.modern.InMemorySyncToolRepository;
import org.springframework.ai.mcp.server.common.autoconfigure.properties.McpServerProperties;
import org.springframework.ai.mcp.server.webmvc.transport.WebMvcModernServerTransport;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.web.servlet.function.RouterFunction;
import org.springframework.web.servlet.function.ServerResponse;
import tools.jackson.databind.json.JsonMapper;

/**
 * Spring AI auto-configures one protocol at a time. Keep its Streamable HTTP server
 * for existing sessions and serve modern requests from the same annotated methods.
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "spring.ai.mcp.server.enabled", havingValue = "true")
class ModernMcpConfiguration {
    private static final long METADATA_TTL = Duration.ofMinutes(5).toMillis();

    @Bean
    WebMvcModernServerTransport modernTransport(JvmWireMcpTools tools, JvmWireMcpResources resources,
            McpServerProperties properties,
            @Value("${spring.ai.mcp.server.streamable-http.mcp-endpoint}") String endpoint,
            @Qualifier("mcpServerJsonMapper") JsonMapper mapper) {
        var json = new JacksonMcpJsonMapper(mapper);
        var toolProvider = new SyncModernMcpToolProvider(List.of(tools));
        var resourceProvider = new SyncModernMcpResourceProvider(List.of(resources));
        toolProvider.setJsonMapper(json);
        resourceProvider.setJsonMapper(json);
        var toolRepo = InMemorySyncToolRepository.builder().tools(toolProvider.getTools()).build();
        var resourceRepo = InMemorySyncResourceRepository.builder().resources(resourceProvider.getResources()).build();
        var server = McpServer.builder()
                .serverInfo(Implementation.builder(properties.getName(), properties.getVersion()).build())
                .instructions(properties.getInstructions())
                .jsonMapper(json)
                .discoverCache(METADATA_TTL, CacheScope.PUBLIC)
                .feature(ToolsFeature.ofSync(toolRepo, json, McpJsonDefaults.getSchemaValidator(), METADATA_TTL, CacheScope.PUBLIC))
                .feature(ResourcesFeature.ofSync(resourceRepo, json, METADATA_TTL, CacheScope.PUBLIC))
                .build();
        return WebMvcModernServerTransport.builder(server).jsonMapper(json).messageEndpoint(endpoint).build();
    }

    @Bean
    @Order(Ordered.HIGHEST_PRECEDENCE)
    RouterFunction<ServerResponse> modernRoutes(WebMvcModernServerTransport transport) {
        var router = transport.getRouterFunction();
        return request -> {
            String version = request.headers().firstHeader("MCP-Protocol-Version");
            boolean modern = request.headers().firstHeader("Mcp-Method") != null
                    || (version != null && version.compareTo("2026-07-28") >= 0);
            return modern ? router.route(request) : Optional.empty();
        };
    }
}
