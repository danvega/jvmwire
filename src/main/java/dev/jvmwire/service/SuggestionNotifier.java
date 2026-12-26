package dev.jvmwire.service;

import dev.jvmwire.persistence.SuggestionRepository.Suggestion;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import tools.jackson.databind.ObjectMapper;

import static org.springframework.web.util.HtmlUtils.htmlEscape;

@Component
public class SuggestionNotifier {
    private static final Logger log = LoggerFactory.getLogger(SuggestionNotifier.class);
    private static final URI ENDPOINT = URI.create("https://api.resend.com/emails");

    private final HttpClient http;
    private final ObjectMapper json;
    private final String siteUrl;
    private final String apiKey;
    private final String from;
    private final String to;

    public SuggestionNotifier(HttpClient http, ObjectMapper json,
                              @Value("${jvmwire.site-url}") String siteUrl,
                              @Value("${jvmwire.suggestions.resend-api-key}") String apiKey,
                              @Value("${jvmwire.suggestions.from}") String from,
                              @Value("${jvmwire.suggestions.to}") String to) {
        this.http = http;
        this.json = json;
        this.siteUrl = siteUrl.replaceFirst("/+$", "");
        this.apiKey = apiKey.strip();
        this.from = from.strip();
        this.to = to.strip();
        if (!configured() && !(apiKey.isBlank() && from.isBlank() && to.isBlank())) {
            log.warn("Source suggestion email disabled. Configure the Resend key, sender and recipient together.");
        }
    }

    private boolean configured() {
        return !apiKey.isEmpty() && !from.isEmpty() && !to.isEmpty();
    }

    // Spring invokes this only after commit. Never wait for Resend on the submission thread.
    @TransactionalEventListener
    public void onSuggestion(Suggestion suggestion) {
        if (!configured()) return;
        try {
            var request = HttpRequest.newBuilder(ENDPOINT)
                    .timeout(Duration.ofSeconds(10))
                    .header("Authorization", "Bearer " + apiKey)
                    .header("Content-Type", "application/json")
                    .header("User-Agent", "JVMWire/1.0")
                    .POST(HttpRequest.BodyPublishers.ofString(message(suggestion)))
                    .build();
            http.sendAsync(request, HttpResponse.BodyHandlers.discarding())
                    .whenComplete((response, failure) -> {
                        if (failure != null) {
                            log.warn("Resend request failed for suggestion {}", suggestion.id());
                        } else if (response.statusCode() / 100 != 2) {
                            log.warn("Resend returned HTTP {} for suggestion {}", response.statusCode(), suggestion.id());
                        }
                    });
        } catch (RuntimeException ex) {
            // Error details can contain headers or reader-submitted data.
            log.warn("Could not start email for suggestion {} ({})", suggestion.id(), ex.getClass().getSimpleName());
        }
    }

    private String message(Suggestion suggestion) {
        String review = siteUrl + "/admin/sources/new?suggestionId=" + suggestion.id();
        String feed = suggestion.feedUrl().isBlank() ? "Not provided" : suggestion.feedUrl();
        String text = """
                A reader suggested a source for JVM Wire.

                Publication: %s
                Website: %s
                Feed: %s

                Review suggestion: %s
                """.formatted(suggestion.name(), suggestion.siteUrl(), feed, review);
        String html = """
                <h2>New source for review</h2>
                <p><strong>Publication</strong><br>%s</p>
                <p><strong>Website</strong><br>%s</p>
                <p><strong>Feed</strong><br>%s</p>
                <p><a href="%s" style="display:inline-block;padding:12px 18px;background:#173840;color:white;text-decoration:none;border-radius:5px">Review suggestion</a></p>
                """.formatted(htmlEscape(suggestion.name()), htmlEscape(suggestion.siteUrl()),
                        htmlEscape(feed), htmlEscape(review));
        return json.writeValueAsString(Map.of("from", from, "to", List.of(to),
                "subject", "JVM Wire | New source suggestion #" + suggestion.id(), "text", text, "html", html));
    }
}
