package dev.jvmwire.web;

import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import java.util.Map;
import org.springframework.boot.webmvc.autoconfigure.error.ErrorViewResolver;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.ModelAndView;

/** Customize only HTML errors. Spring Boot still handles content negotiation and API errors. */
@Component
public class ErrorPageResolver implements ErrorViewResolver {
    @Override
    public ModelAndView resolveErrorView(HttpServletRequest request, HttpStatus status, Map<String, Object> model) {
        var copy = copyFor(status);
        // Don't expose the request, exception or internal error attributes to the template.
        return new ModelAndView("error_page", Map.of(
                "code", status.value(), "headline", copy.headline(), "description", copy.description(),
                "mastheadDate", TimeFormatter.mastheadDate(Instant.now())), status);
    }

    private record Copy(String headline, String description) {}

    private static Copy copyFor(HttpStatus status) {
        return switch (status) {
            case BAD_REQUEST -> new Copy("Invalid request", "Check the link or the information you entered and try again.");
            case UNAUTHORIZED -> new Copy("Sign in required", "Please sign in to access this page.");
            case FORBIDDEN -> new Copy("Access denied", "You don’t have permission to do that. If you submitted a form, reload it and try again.");
            case NOT_FOUND -> new Copy("Page not found", "This page may have moved or the link may be out of date.");
            case METHOD_NOT_ALLOWED -> new Copy("Action unavailable", "Go back and use the links or buttons on the page.");
            case REQUEST_TIMEOUT -> new Copy("Request timed out", "Check your connection and try again.");
            case CONFLICT -> new Copy("Changes conflict", "Reload the page to see the latest changes before trying again.");
            case GONE -> new Copy("Page removed", "This page is no longer available. Try searching for a related story.");
            case TOO_MANY_REQUESTS -> new Copy("Too many requests", "Please wait a moment before trying again.");
            case BAD_GATEWAY, SERVICE_UNAVAILABLE, GATEWAY_TIMEOUT ->
                    new Copy("Temporarily unavailable", "JVM Wire couldn’t load this page right now. Please try again in a few minutes.");
            default -> status.is5xxServerError()
                    ? new Copy("Something went wrong", "We couldn’t load this page. Please try again in a moment.")
                    : new Copy("Request unsuccessful", "We couldn’t process this request. Check the link and try again.");
        };
    }
}
