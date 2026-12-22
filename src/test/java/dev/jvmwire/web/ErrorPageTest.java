package dev.jvmwire.web;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jvmwire.config.AdminSecurity;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@SpringBootTest(classes = ErrorPageTest.App.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ErrorPageTest {
    @Configuration
    @EnableAutoConfiguration(exclude = DataSourceAutoConfiguration.class)
    @Import({AdminSecurity.class, ErrorPageResolver.class, FailureEndpoint.class})
    static class App {}

    @RestController
    static class FailureEndpoint {
        @GetMapping("/test-failure")
        void fail() {
            throw new IllegalStateException("private diagnostic");
        }

        @GetMapping("/test-status/{code}")
        void status(@PathVariable int code) {
            throw new ResponseStatusException(HttpStatus.valueOf(code), "private diagnostic");
        }
    }

    @LocalServerPort int port;

    private HttpResponse<String> get(String path, String accept) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Accept", accept).build();
        try (var client = HttpClient.newHttpClient()) {
            return client.send(request, HttpResponse.BodyHandlers.ofString());
        }
    }

    @Test
    void missingPageUsesTheSiteLayoutAndKeepsItsStatus() throws Exception {
        var response = get("/foo?private=value", "text/html");
        assertThat(response.statusCode()).isEqualTo(404);
        assertThat(response.body()).contains("Page not found", "Error 404", "edition-picker",
                "theme-toggle", "noindex", "Back to front page", "#wire-search-input")
                .doesNotContain("Whitelabel", "private=value", "googletagmanager.com");
    }

    @ParameterizedTest
    @CsvSource({
        "400, Invalid request", "401, Sign in required", "403, Access denied", "405, Action unavailable",
        "408, Request timed out", "409, Changes conflict", "410, Page removed", "415, Request unsuccessful",
        "429, Too many requests", "501, Something went wrong", "502, Temporarily unavailable",
        "503, Temporarily unavailable", "504, Temporarily unavailable"
    })
    void httpErrorsUseTheSameLayoutAndKeepTheirStatus(int code, String headline) throws Exception {
        var response = get("/test-status/" + code, "text/html");
        assertThat(response.statusCode()).isEqualTo(code);
        assertThat(response.body()).contains(headline, "Error " + code, "edition-picker", "theme-toggle")
                .doesNotContain("private diagnostic", "Whitelabel");
    }

    @Test
    void serverFailureDoesNotExposeDetails() throws Exception {
        var response = get("/test-failure", "text/html");
        assertThat(response.statusCode()).isEqualTo(500);
        assertThat(response.body()).contains("Something went wrong", "Error 500")
                .doesNotContain("private diagnostic", "Whitelabel", "Exception");
    }

    @ParameterizedTest
    @CsvSource({"/api/missing, 404", "/test-failure, 500"})
    void apiClientsStillGetJson(String path, int status) throws Exception {
        var response = get(path, "application/json");
        assertThat(response.statusCode()).isEqualTo(status);
        assertThat(response.headers().firstValue("Content-Type").orElseThrow()).startsWith("application/json");
        assertThat(response.body()).doesNotContain("<html", "private diagnostic");
    }
}
