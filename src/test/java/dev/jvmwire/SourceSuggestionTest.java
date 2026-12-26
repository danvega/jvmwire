package dev.jvmwire;

import dev.jvmwire.config.AdminSecurity;
import dev.jvmwire.persistence.SourceRepository;
import dev.jvmwire.persistence.SuggestionRepository;
import dev.jvmwire.persistence.SuggestionRepository.Result;
import dev.jvmwire.persistence.SuggestionRepository.Suggestion;
import dev.jvmwire.service.NewsService;
import dev.jvmwire.web.SourceAdminController;
import dev.jvmwire.web.SuggestionController;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = {SuggestionController.class, SourceAdminController.class},
        properties = "jvmwire.admin.password=test-password")
@Import(AdminSecurity.class)
class SourceSuggestionTest {
    @Autowired MockMvc mvc;
    @MockitoBean SourceRepository sources;
    @MockitoBean SuggestionRepository suggestions;
    @MockitoBean NewsService news;
    private static final String SITE = "https://example.org";
    private static final String FORM = "/sources/suggest";

    @Test
    void permitsReadersToSuggestWithoutEnablingOrFetching() throws Exception {
        mvc.perform(get(FORM)).andExpect(view().name("suggest_source")).andExpect(model().attributeExists("token"));
        when(suggestions.submit("Example", SITE, "")).thenReturn(Result.SAVED);
        mvc.perform(post(FORM).with(csrf()).param("name", " Example ").param("siteUrl", SITE).param("enabled","true"))
                .andExpect(redirectedUrl("/sources")).andExpect(flash().attributeExists("feedback"));
        verify(suggestions).submit("Example", SITE, "");
        verifyNoInteractions(sources, news);
    }

    @Test
    void rejectsMissingTokensAndAnonymousModeration() throws Exception {
        mvc.perform(post(FORM)).andExpect(status().isForbidden());
        mvc.perform(post("/admin/suggestions/1/dismiss").with(csrf())).andExpect(redirectedUrl("/admin/login"));
        mvc.perform(get("/admin/sources/new?suggestionId=1")).andExpect(redirectedUrl("/admin/login"));
        verifyNoInteractions(suggestions);
    }

    @Test
    void returnsToTheSuggestedSourceAfterSigningIn() throws Exception {
        var session = new MockHttpSession();
        mvc.perform(get("/admin/sources/new?suggestionId=7").session(session))
                .andExpect(redirectedUrl("/admin/login"));
        mvc.perform(post("/admin/login").session(session).with(csrf())
                        .param("username", "admin").param("password", "test-password"))
                .andExpect(redirectedUrlPattern("**/admin/sources/new?suggestionId=7*"));
    }

    @Test
    void ignoresSpamAndRejectsInvalidLinks() throws Exception {
        mvc.perform(post(FORM).with(csrf()).param("company", "spam").param("name","Spam").param("siteUrl",SITE))
                .andExpect(redirectedUrl("/sources"));
        for (String bad : new String[]{"file:///feed", "https://127.0.0.1/feed", "http://example.org", "https://name@example.org"}) {
            mvc.perform(post(FORM).with(csrf()).param("name", "Example").param("siteUrl", SITE).param("feedUrl", bad))
                    .andExpect(view().name("suggest_source")).andExpect(model().attributeExists("error"));
        }
        verifyNoInteractions(suggestions, sources);
    }

    @Test
    void handlesDuplicatesAndFullQueue() throws Exception {
        when(suggestions.submit("Example", SITE, SITE+"/rss")).thenReturn(Result.DUPLICATE, Result.FULL);
        for (int i=0; i<2; i++) {
            var result = mvc.perform(post(FORM).with(csrf()).param("name", "Example")
                    .param("siteUrl",SITE).param("feedUrl", SITE+"/rss"));
            if (i == 0) result.andExpect(redirectedUrl("/sources")).andExpect(flash().attributeExists("feedback"));
            else result.andExpect(view().name("suggest_source")).andExpect(model().attributeExists("error"));
        }
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void adminCanReviewAndDismissWithoutAdding() throws Exception {
        when(suggestions.find(7)).thenReturn(Optional.of(new Suggestion(7, "Example", SITE, "")));
        mvc.perform(get("/admin/sources/new?suggestionId=7")).andExpect(view().name("admin_source_form"))
                .andExpect(model().attribute("suggestionId", 7L));
        mvc.perform(post("/admin/sources").with(csrf()).param("suggestionId","7").param("name","Example")
                .param("siteUrl",SITE).param("url","").param("sourceType","RSS_ATOM").param("primaryTopic","JAVA")
                .param("trustWeight","15").param("fetchIntervalMinutes","30").param("enabled","true"))
                .andExpect(model().attributeExists("error","suggestionId"));
        verify(suggestions, never()).dismiss(anyLong());
        mvc.perform(post("/admin/suggestions/7/dismiss").with(csrf())).andExpect(redirectedUrl("/admin/sources"));
        verify(suggestions).dismiss(7);
        verifyNoInteractions(sources);
    }
}
