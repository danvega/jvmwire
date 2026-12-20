package dev.jvmwire;

import dev.jvmwire.web.CanonicalDomainFilter;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.assertj.core.api.Assertions.assertThat;

class CanonicalDomainFilterTest {
    private final CanonicalDomainFilter filter = new CanonicalDomainFilter();

    @Test
    void redirectsDotComToDotDevPreservingPathAndQuery() throws Exception {
        var request = new MockHttpServletRequest("GET", "/story/42");
        request.setServerName("JVMWire.com");
        request.setQueryString("q=spring%20ai&ref=wire");
        var response = new MockHttpServletResponse();
        filter.doFilter(request, response, new MockFilterChain());
        assertThat(response.getStatus()).isEqualTo(308);
        assertThat(response.getHeader("Location")).isEqualTo("https://jvmwire.dev/story/42?q=spring%20ai&ref=wire");
    }

    @Test
    void usesMethodPreservingRedirectForMcp() throws Exception {
        var request = new MockHttpServletRequest("POST", "/mcp");
        request.setServerName("jvmwire.com");
        var response = new MockHttpServletResponse();
        filter.doFilter(request, response, new MockFilterChain());
        assertThat(response.getStatus()).isEqualTo(308);
        assertThat(response.getHeader("Location")).isEqualTo("https://jvmwire.dev/mcp");
    }

    @Test
    void leavesPrimaryAndHealthCheckHostsAlone() throws Exception {
        for (String host : new String[]{"jvmwire.dev", "healthcheck.railway.app"}) {
            var request = new MockHttpServletRequest("GET", "/");
            request.setServerName(host);
            var chain = new MockFilterChain();
            filter.doFilter(request, new MockHttpServletResponse(), chain);
            assertThat(chain.getRequest()).isSameAs(request);
        }
    }
}
