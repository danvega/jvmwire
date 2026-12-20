package dev.jvmwire.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Set;
import java.util.Locale;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.core.Ordered;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
@Profile("prod")
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class CanonicalDomainFilter extends OncePerRequestFilter {
    private static final Set<String> ALIASES = Set.of("jvmwire.com", "www.jvmwire.com", "www.jvmwire.dev");

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        if (!ALIASES.contains(request.getServerName().toLowerCase(Locale.ROOT))) {
            chain.doFilter(request, response);
            return;
        }
        // Preserve encoded paths, query strings and HTTP methods (including MCP POSTs).
        String query = request.getQueryString();
        response.setStatus(308);
        response.setHeader("Location", "https://jvmwire.dev" + request.getRequestURI()
                + (query == null ? "" : "?" + query));
    }
}
