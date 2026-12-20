package dev.jvmwire;

import dev.jvmwire.config.AdminSecurity;
import dev.jvmwire.persistence.ArticleRepository.SitemapStory;
import dev.jvmwire.service.NewsService;
import dev.jvmwire.web.SitemapController;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(SitemapController.class)
@Import(AdminSecurity.class)
class SitemapTest {
    @Autowired MockMvc mvc;
    @MockitoBean NewsService news;

    @Test
    void robotsPointsToTheSitemapAndKeepsCrawlersOutOfAdmin() throws Exception {
        mvc.perform(get("/robots.txt"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Disallow: /admin\n")))
                .andExpect(content().string(containsString("Sitemap: https://jvmwire.dev/sitemap.xml")));
    }

    @Test
    void sitemapListsSectionsTopicsAndCanonicalStoryPages() throws Exception {
        when(news.getSitemapStories(any(), anyInt())).thenReturn(List.of(
                new SitemapStory(42, Instant.parse("2026-12-19T15:30:12.345Z")),
                new SitemapStory(7, Instant.parse("2026-12-18T09:00:00Z"))));

        mvc.perform(get("/sitemap.xml"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("application/xml"))
                .andExpect(content().string(startsWith("<?xml version=\"1.0\" encoding=\"UTF-8\"?>")))
                .andExpect(content().string(containsString(
                        "<url><loc>https://jvmwire.dev/</loc><lastmod>2026-12-19T15:30:12Z</lastmod></url>")))
                .andExpect(content().string(containsString("<loc>https://jvmwire.dev/?topic=release</loc>")))
                .andExpect(content().string(containsString("<url><loc>https://jvmwire.dev/jeps</loc></url>")))
                .andExpect(content().string(containsString("<loc>https://jvmwire.dev/agents</loc>")))
                .andExpect(content().string(containsString(
                        "<url><loc>https://jvmwire.dev/story/7</loc><lastmod>2026-12-18T09:00:00Z</lastmod></url>")))
                .andExpect(content().string(not(containsString("/admin"))))
                .andExpect(content().string(not(containsString("/sources/suggest"))));
    }

    @Test
    void sitemapStillListsPagesWhenThereAreNoStories() throws Exception {
        when(news.getSitemapStories(any(), anyInt())).thenReturn(List.of());
        mvc.perform(get("/sitemap.xml"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("<url><loc>https://jvmwire.dev/</loc></url>")))
                .andExpect(content().string(not(containsString("/story/"))));
    }
}
