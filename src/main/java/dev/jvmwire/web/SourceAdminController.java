package dev.jvmwire.web;

import dev.jvmwire.domain.Source;
import dev.jvmwire.domain.SourceSettings;
import dev.jvmwire.domain.SourceType;
import dev.jvmwire.domain.Topic;
import dev.jvmwire.ingest.FeedUrls;
import dev.jvmwire.persistence.SourceRepository;
import dev.jvmwire.persistence.SuggestionRepository;
import dev.jvmwire.service.NewsService;
import jakarta.servlet.http.HttpServletRequest;
import java.net.UnknownHostException;
import java.time.Instant;
import java.util.Comparator;
import org.springframework.http.HttpStatus;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/admin")
public class SourceAdminController {
    private final SourceRepository sources;
    private final NewsService news;
    private final SuggestionRepository suggestions;
    private final InMemoryUserDetailsManager users;

    public SourceAdminController(SourceRepository sources, NewsService news,
                                 InMemoryUserDetailsManager users, SuggestionRepository suggestions) {
        this.sources = sources;
        this.news = news;
        this.suggestions = suggestions;
        this.users = users;
    }

    @ModelAttribute
    void common(HttpServletRequest request, Model model) {
        var csrf = (CsrfToken) request.getAttribute(CsrfToken.class.getName());
        model.addAttribute("token", csrf.getToken());
        model.addAttribute("mastheadDate", TimeFormatter.mastheadDate(Instant.now()));
    }

    @GetMapping("/login")
    String login(@RequestParam(required = false) String error, Model model) {
        model.addAttribute("failed", error != null);
        model.addAttribute("configured", users.userExists("admin"));
        return "admin_login";
    }

    @GetMapping({"", "/", "/sources"})
    String index(Model model) {
        var feeds = news.listFeedHealth().stream()
                .sorted(Comparator.comparing(f -> f.name(), String.CASE_INSENSITIVE_ORDER)).toList();
        model.addAttribute("feeds", feeds);
        model.addAttribute("enabledCount", feeds.stream().filter(f -> f.enabled()).count());
        model.addAttribute("suggestions", suggestions.pending());
        return "admin_sources";
    }

    @GetMapping("/sources/new")
    String create(@RequestParam(required = false) Long suggestionId, Model model) {
        if (suggestionId != null) {
            var item = suggestions.find(suggestionId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
            model.addAttribute("suggestionId", suggestionId);
            return editor(model, null, new SourceSettings(item.name(), item.feedUrl(), item.siteUrl(),
                    SourceType.RSS_ATOM, Topic.JAVA, 15, 30, true), "");
        }
        var defaults = new SourceSettings("", "", "", SourceType.RSS_ATOM, Topic.JAVA, 15, 30, true);
        return editor(model, null, defaults, "");
    }

    @PostMapping("/suggestions/{id}/dismiss")
    String dismiss(@PathVariable long id, RedirectAttributes redirect) {
        suggestions.dismiss(id);
        redirect.addFlashAttribute("message", "Suggestion dismissed.");
        return "redirect:/admin/sources";
    }

    @GetMapping("/sources/{slug}/edit")
    String edit(@PathVariable String slug, Model model) {
        Source source = find(slug);
        return editor(model, source, SourceSettings.from(source), "");
    }

    @PostMapping({"/sources", "/sources/{slug}"})
    String save(@PathVariable(required = false) String slug, @ModelAttribute SourceSettings settings,
                BindingResult binding, @RequestParam(required = false) Long suggestionId,
                Model model, RedirectAttributes redirect) {
        if (suggestionId != null && slug == null) {
            if (suggestions.find(suggestionId).isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
            model.addAttribute("suggestionId", suggestionId);
        }
        Source current = slug == null ? null : find(slug);
        if (binding.hasErrors()) {
            return editor(model, current, settings, "Check the topic, format, weight and polling interval.");
        }
        try {
            validate(settings, current);
            String saved = sources.save(slug, settings);
            if (suggestionId != null && slug == null) suggestions.dismiss(suggestionId);
            redirect.addFlashAttribute("message", settings.name() + (current == null ? " added." : " updated."));
            return "redirect:/admin/sources#feed-" + saved;
        } catch (IllegalArgumentException ex) {
            return editor(model, current, settings, ex.getMessage());
        }
    }

    @PostMapping("/sources/{slug}/enabled")
    String toggle(@PathVariable String slug, @RequestParam boolean enabled, RedirectAttributes redirect) {
        Source source = find(slug);
        sources.setEnabled(slug, enabled);
        redirect.addFlashAttribute("message", source.name() + (enabled ? " enabled." : " disabled."));
        return "redirect:/admin/sources#feed-" + slug;
    }

    private Source find(String slug) {
        return sources.findBySlug(slug).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    private String editor(Model model, Source source, SourceSettings settings, String error) {
        model.addAttribute("slug", source == null ? "" : source.slug());
        model.addAttribute("fixed", source != null && fixedEndpoint(source.sourceType()));
        model.addAttribute("form", settings);
        model.addAttribute("error", error);
        return "admin_source_form";
    }

    private static boolean fixedEndpoint(SourceType type) {
        return type == SourceType.HN_ALGOLIA || type == SourceType.TRACKER;
    }

    static void validate(SourceSettings form, Source current) {
        if (form.name().isBlank() || form.name().length() > 200)
            throw new IllegalArgumentException("Enter a source name of up to 200 characters.");
        if (form.primaryTopic() == null || form.sourceType() == null)
            throw new IllegalArgumentException("Choose a topic and a feed format.");
        if (form.trustWeight() < 0 || form.trustWeight() > 100)
            throw new IllegalArgumentException("Weight must be between 0 and 100.");
        if (form.fetchIntervalMinutes() < 5 || form.fetchIntervalMinutes() > 10080)
            throw new IllegalArgumentException("Poll every 5 to 10,080 minutes.");
        try {
            FeedUrls.publicUrl(form.siteUrl());
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Enter a public HTTPS website URL without credentials or fragments.");
        }
        if (current != null && fixedEndpoint(current.sourceType())) {
            if (form.sourceType() != current.sourceType() || !current.url().equals(form.url()))
                throw new IllegalArgumentException("This integration uses a fixed endpoint.");
        } else if (fixedEndpoint(form.sourceType())) {
            throw new IllegalArgumentException("This format is reserved for built-in integrations.");
        } else if (current == null || !current.url().equals(form.url())) {
            try {
                FeedUrls.feedUrl(form.url());
            } catch (IllegalArgumentException ex) {
                throw new IllegalArgumentException("Enter a public HTTPS feed URL without credentials or fragments.");
            } catch (UnknownHostException ex) {
                throw new IllegalArgumentException("The feed host could not be resolved. Check the address and try again.");
            }
        }
    }
}
