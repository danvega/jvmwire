package dev.jvmwire;

import dev.jvmwire.config.AdminSecurity;
import dev.jvmwire.domain.Source;
import dev.jvmwire.domain.SourceSettings;
import dev.jvmwire.domain.SourceType;
import dev.jvmwire.domain.Topic;
import dev.jvmwire.persistence.SourceRepository;
import dev.jvmwire.persistence.SuggestionRepository;
import dev.jvmwire.service.NewsService;
import dev.jvmwire.web.SourceAdminController;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(SourceAdminController.class)
@Import(AdminSecurity.class)
class SourceAdminTest {
    @Autowired MockMvc mvc;
    @MockitoBean SourceRepository sources;
    @MockitoBean NewsService news;
    @MockitoBean SuggestionRepository suggestions;

    private final Source source = new Source(1, "example", "Example", "https://example.org/feed",
            "https://example.org", SourceType.RSS_ATOM, Topic.JAVA, 10, 30, false,
            null, null, null, null, null, 0, null);

    @Test
    void requiresLoginEvenWithCsrfToken() throws Exception {
        mvc.perform(get("/admin/sources")).andExpect(redirectedUrl("/admin/login"));
        mvc.perform(post("/admin/sources/example/enabled").param("enabled", "true").with(csrf()))
                .andExpect(redirectedUrl("/admin/login"));
        verifyNoInteractions(sources);
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void rejectsMissingCsrfToken() throws Exception {
        mvc.perform(post("/admin/sources")).andExpect(status().isForbidden());
        mvc.perform(post("/sources/refresh")).andExpect(status().isForbidden());
        verifyNoInteractions(sources);
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void enablesAnExistingSourceWithoutReplacingIt() throws Exception {
        when(sources.findBySlug("example")).thenReturn(Optional.of(source));
        mvc.perform(post("/admin/sources/example/enabled").param("enabled", "true").with(csrf()))
                .andExpect(redirectedUrl("/admin/sources#feed-example"));
        verify(sources).setEnabled("example", true);
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void renamingDoesNotChangeIdentity() throws Exception {
        when(sources.findBySlug("example")).thenReturn(Optional.of(source));
        when(sources.save(eq("example"), any())).thenReturn("example");
        mvc.perform(post("/admin/sources/example").with(csrf())
                        .param("name", "Updated").param("url", source.url()).param("siteUrl", source.siteUrl())
                        .param("primaryTopic", "AI").param("sourceType", "RSS_ATOM")
                        .param("trustWeight", "20").param("fetchIntervalMinutes", "10").param("enabled", "false"))
                .andExpect(redirectedUrl("/admin/sources#feed-example"));
        verify(sources).save("example", new SourceSettings("Updated", source.url(), source.siteUrl(),
                SourceType.RSS_ATOM, Topic.AI, 20, 10, false));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void keepsTheFormWhenTheUrlIsAlreadyInUse() throws Exception {
        when(sources.findBySlug("example")).thenReturn(Optional.of(source));
        when(sources.save(eq("example"), any())).thenThrow(new IllegalArgumentException("Duplicate URL"));
        mvc.perform(post("/admin/sources/example").with(csrf())
                        .param("name", "Updated").param("url", source.url()).param("siteUrl", source.siteUrl())
                        .param("primaryTopic", "AI").param("sourceType", "RSS_ATOM")
                        .param("trustWeight", "20").param("fetchIntervalMinutes", "10").param("enabled", "false"))
                .andExpect(view().name("admin_source_form"))
                .andExpect(model().attribute("error", "Duplicate URL"));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void refusesPrivateOrInvalidFeeds() throws Exception {
        for (String url : new String[]{"https://127.0.0.1/feed", "file:///feed", "https://user@example.org/data"}) {
            mvc.perform(post("/admin/sources").with(csrf()).param("name", "Invalid").param("url", url)
                            .param("siteUrl", source.siteUrl()).param("sourceType", "RSS_ATOM")
                            .param("primaryTopic", "SPRING").param("trustWeight", "20")
                            .param("fetchIntervalMinutes", "30").param("enabled", "true"))
                    .andExpect(view().name("admin_source_form")).andExpect(model().attributeExists("error"));
        }
        verifyNoInteractions(sources);
    }
}
