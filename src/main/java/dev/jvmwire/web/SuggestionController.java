package dev.jvmwire.web;

import dev.jvmwire.ingest.FeedUrls;
import dev.jvmwire.persistence.SuggestionRepository;
import java.time.Instant;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/sources/suggest")
public class SuggestionController {
    private final SuggestionRepository suggestions;

    public SuggestionController(SuggestionRepository suggestions) {
        this.suggestions = suggestions;
    }

    @ModelAttribute
    void common(@RequestAttribute("_csrf") CsrfToken csrf, Model model) {
        model.addAttribute("token", csrf.getToken());
        model.addAttribute("mastheadDate", TimeFormatter.mastheadDate(Instant.now()));
    }

    @GetMapping
    String form() {
        return "suggest_source";
    }

    @PostMapping
    String submit(@RequestParam(defaultValue = "") String name,
                  @RequestParam(defaultValue = "") String siteUrl,
                  @RequestParam(defaultValue = "") String feedUrl,
                  @RequestParam(defaultValue = "") String company,
                  Model model, RedirectAttributes redirect) {
        if (!company.isBlank()) return "redirect:/sources";
        name = name.strip();
        siteUrl = siteUrl.strip();
        feedUrl = feedUrl.strip();
        model.addAttribute("name", name);
        model.addAttribute("siteUrl", siteUrl);
        model.addAttribute("feedUrl", feedUrl);
        if (name.isBlank() || name.length() > 200 || name.chars().anyMatch(Character::isISOControl)) {
            model.addAttribute("error", "Enter a publication name of up to 200 characters.");
            return "suggest_source";
        }
        // Syntax only. Never resolve or fetch a reader's URL during submission.
        try {
            FeedUrls.publicUrl(siteUrl);
            if (!feedUrl.isEmpty()) FeedUrls.publicUrl(feedUrl);
        } catch (IllegalArgumentException ex) {
            model.addAttribute("error", "Use public HTTPS links without login details or # fragments.");
            return "suggest_source";
        }
        switch (suggestions.submit(name, siteUrl, feedUrl)) {
            case FULL -> {
                model.addAttribute("error", "The review queue is full. Please try again later.");
                return "suggest_source";
            }
            case DUPLICATE -> redirect.addFlashAttribute("feedback", "This source is already listed or awaiting review.");
            case SAVED -> redirect.addFlashAttribute("feedback", "Thanks! Your suggestion is waiting for review.");
        }
        return "redirect:/sources";
    }
}
