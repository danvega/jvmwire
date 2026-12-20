package dev.jvmwire.ingest;

import dev.jvmwire.config.AppProperties;
import dev.jvmwire.domain.Source;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.springframework.stereotype.Component;

@Component
public class FeedFetcher {

    private static final int MAX_BODY_BYTES = 5 * 1024 * 1024;

    private final HttpClient httpClient;
    private final AppProperties properties;

    public FeedFetcher(HttpClient feedHttpClient, AppProperties properties) {
        this.httpClient = feedHttpClient;
        this.properties = properties;
    }

    public record FetchResult(
            int statusCode,
            byte[] body,
            String etag,
            String lastModified,
            boolean notModified
    ) {}

    private long lastDevRequest;

    private synchronized void paceDevRequests() throws InterruptedException {
        long gap = java.util.concurrent.TimeUnit.SECONDS.toNanos(3);
        if (lastDevRequest != 0)
            java.util.concurrent.TimeUnit.NANOSECONDS.sleep(gap - (System.nanoTime() - lastDevRequest));
        lastDevRequest = System.nanoTime();
    }

    public FetchResult fetch(Source source, boolean useConditionalHeaders) throws IOException, InterruptedException {
        if (source.sourceType() == dev.jvmwire.domain.SourceType.DEV) paceDevRequests();
        String address = source.url();
        if (source.slug().startsWith("nvd-") && source.sourceType() == dev.jvmwire.domain.SourceType.TRACKER) {
            var end = java.time.Instant.now().truncatedTo(java.time.temporal.ChronoUnit.SECONDS);
            address += "&pubStartDate=" + end.minus(java.time.Duration.ofDays(110)) + "&pubEndDate=" + end;
        }
        URI uri = FeedUrls.feedUrl(address);
        for (int redirects = 0; redirects <= 5; redirects++) {
            HttpResponse<byte[]> response = request(source, uri, useConditionalHeaders);
            int status = response.statusCode();
            if (status != 301 && status != 302 && status != 303 && status != 307 && status != 308) {
                return result(response, source.url());
            }
            String location = response.headers().firstValue("Location")
                    .orElseThrow(() -> new IOException("Redirect missing Location"));
            uri = FeedUrls.feedUrl(uri.resolve(location).toString());
        }
        throw new IOException("Too many feed redirects");
    }

    private HttpResponse<byte[]> request(Source source, URI uri, boolean useConditionalHeaders)
            throws IOException, InterruptedException {
        HttpRequest.Builder req = HttpRequest.newBuilder(uri)
                .timeout(properties.ingest().requestTimeout())
                .header("User-Agent", properties.ingest().userAgent())
                .header("Accept", "application/atom+xml, application/rss+xml, application/xml, text/xml, application/json;q=0.9, */*;q=0.5")
                .GET();

        if (source.sourceType() == dev.jvmwire.domain.SourceType.TRACKER)
            req.setHeader("Accept", "*/*");
        if (useConditionalHeaders) {
            if (source.etag() != null && !source.etag().isBlank()) {
                req.header("If-None-Match", source.etag());
            }
            if (source.lastModified() != null && !source.lastModified().isBlank()) {
                req.header("If-Modified-Since", source.lastModified());
            }
        }

        return httpClient.send(req.build(), HttpResponse.BodyHandlers.ofByteArray());
    }

    private FetchResult result(HttpResponse<byte[]> response, String url) throws IOException {
        int status = response.statusCode();
        if (status == 304) {
            return new FetchResult(304, new byte[0], null, null, true);
        }
        if (status < 200 || status >= 300) {
            throw new IOException("HTTP " + status + " from " + url);
        }
        byte[] body = response.body() == null ? new byte[0] : response.body();
        if (body.length > MAX_BODY_BYTES) {
            throw new IOException("Feed exceeds size limit (" + body.length + " bytes)");
        }
        String etag = response.headers().firstValue("ETag").orElse(null);
        String lastMod = response.headers().firstValue("Last-Modified").orElse(null);
        return new FetchResult(status, body, etag, lastMod, false);
    }

    public String fetchJson(String url) throws IOException, InterruptedException {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(properties.ingest().requestTimeout())
                .header("User-Agent", properties.ingest().userAgent())
                .header("Accept", "application/json")
                .GET()
                .build();

        HttpResponse<String> response = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new IOException("HTTP " + response.statusCode() + " from " + url);
        }
        return response.body();
    }
}
