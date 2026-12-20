package dev.jvmwire.web;

import dev.jvmwire.config.AdminSecurity;
import dev.jvmwire.config.AppProperties;
import dev.jvmwire.events.LiveUpdateHub;
import dev.jvmwire.ingest.IngestionService;
import dev.jvmwire.persistence.SourceRepository;
import dev.jvmwire.persistence.SuggestionRepository;
import dev.jvmwire.service.NewsService;
import gg.jte.ContentType;
import gg.jte.TemplateEngine;
import gg.jte.springframework.boot.autoconfigure.ServletJteAutoConfiguration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest({HomeController.class, SourceAdminController.class})
@Import(AdminSecurity.class)
@ImportAutoConfiguration(ServletJteAutoConfiguration.class)
class AnalyticsTest {
    @Autowired MockMvc mvc;
    @MockitoBean NewsService news;
    @MockitoBean IngestionService ingestion;
    @MockitoBean LiveUpdateHub live;
    @MockitoBean AppProperties properties;
    @MockitoBean SourceRepository sources;
    @MockitoBean SuggestionRepository suggestions;

    @TestConfiguration
    static class Templates {
        @Bean
        TemplateEngine templateEngine() {
            return TemplateEngine.createPrecompiled(ContentType.Html);
        }
    }

    @AfterEach
    void clearMeasurementId() {
        Analytics.configure("");
    }

    @Test
    void rendersNoTagWithoutAMeasurementId() throws Exception {
        mvc.perform(get("/privacy"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("What JVM Wire collects")))
                .andExpect(content().string(not(containsString("googletagmanager"))));
    }

    @Test
    void rendersTheTagWithAdSignalsOff() throws Exception {
        Analytics.configure("G-TEST1234");
        mvc.perform(get("/privacy"))
                .andExpect(content().string(containsString(
                        "https://www.googletagmanager.com/gtag/js?id=G-TEST1234")))
                .andExpect(content().string(containsString(
                        "gtag('config', 'G-TEST1234', {allow_google_signals: false, allow_ad_personalization_signals: false});")))
                .andExpect(content().string(containsString("<a href=\"/privacy\">Privacy</a>")));
    }

    @Test
    void ignoresAMalformedMeasurementId() throws Exception {
        Analytics.configure("G-1'</script><script>alert(1)");
        mvc.perform(get("/privacy"))
                .andExpect(content().string(not(containsString("googletagmanager"))));
    }

    @Test
    void leavesAdminPagesUntracked() throws Exception {
        Analytics.configure("G-TEST1234");
        mvc.perform(get("/admin/login"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Admin sign in")))
                .andExpect(content().string(not(containsString("googletagmanager"))));
    }
}
