package dev.jvmwire;

import dev.jvmwire.persistence.SuggestionRepository.Suggestion;
import dev.jvmwire.service.SuggestionNotifier;
import java.io.IOException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Flow;
import java.util.concurrent.TimeUnit;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@SpringJUnitConfig
@TestPropertySource(properties = {
        "jvmwire.site-url=https://wire.example/",
        "jvmwire.suggestions.resend-api-key=test-key",
        "jvmwire.suggestions.from=editor@wire.example",
        "jvmwire.suggestions.to=inbox@wire.example"
})
class SuggestionNotifierTest {
    @Configuration
    @EnableTransactionManagement
    @Import({SuggestionNotifier.class, JsonMapper.class})
    static class Config {}

    @MockitoBean HttpClient http;
    @Autowired ApplicationEventPublisher events;
    @Autowired SuggestionNotifier notifier;
    @Autowired JsonMapper json;

    private static final Suggestion ITEM = new Suggestion(7, "<img src=x> & Co",
            "https://example.org/", "https://example.org/rss?a=1&b=2");

    @Test
    void sendsOnlyAfterCommitAndEscapesReaderInput() throws Exception {
        var dataSource = mock(DataSource.class);
        when(dataSource.getConnection()).thenReturn(mock(Connection.class));
        var tx = new TransactionTemplate(new DataSourceTransactionManager(dataSource));
        tx.executeWithoutResult(status -> {
            events.publishEvent(ITEM);
            status.setRollbackOnly();
        });
        verifyNoInteractions(http);

        // An outstanding request must not block the transaction.
        when(http.sendAsync(any(), any())).thenReturn(new CompletableFuture<>());
        tx.executeWithoutResult(status -> {
            events.publishEvent(ITEM);
            verifyNoInteractions(http);
        });
        HttpRequest request = sentRequest();
        assertThat(request.uri().toString()).isEqualTo("https://api.resend.com/emails");
        assertThat(request.method()).isEqualTo("POST");
        assertThat(request.headers().firstValue("Authorization")).contains("Bearer test-key");
        var body = json.readTree(bodyOf(request));
        assertThat(body.get("from").asString()).isEqualTo("editor@wire.example");
        assertThat(body.get("to").get(0).asString()).isEqualTo("inbox@wire.example");
        String review = "https://wire.example/admin/sources/new?suggestionId=7";
        assertThat(body.get("html").asString()).contains("href=\"" + review + "\"", "&lt;img", "a=1&amp;b=2")
                .doesNotContain("<img", "test-key");
        assertThat(body.get("text").asString()).contains(ITEM.name(), ITEM.siteUrl(), ITEM.feedUrl(), review);
    }

    @Test
    void missingConfigurationDoesNotSend() {
        new SuggestionNotifier(http, json, "https://wire.example", "", "", "").onSuggestion(ITEM);
        new SuggestionNotifier(http, json, "https://wire.example", "test-key", "sender", " ").onSuggestion(ITEM);
        verifyNoInteractions(http);
    }

    @Test
    void toleratesTransportFailureAndAnOmittedFeed() throws Exception {
        when(http.sendAsync(any(), any())).thenReturn(CompletableFuture.failedFuture(new IOException()));
        notifier.onSuggestion(new Suggestion(8, "Example", "https://example.org", ""));
        assertThat(bodyOf(sentRequest())).contains("Not provided");
    }

    private HttpRequest sentRequest() {
        var request = ArgumentCaptor.forClass(HttpRequest.class);
        verify(http).sendAsync(request.capture(), any());
        return request.getValue();
    }

    private String bodyOf(HttpRequest request) throws Exception {
        var subscriber = HttpResponse.BodySubscribers.ofString(StandardCharsets.UTF_8);
        request.bodyPublisher().orElseThrow().subscribe(new Flow.Subscriber<>() {
            public void onSubscribe(Flow.Subscription s) { subscriber.onSubscribe(s); }
            public void onNext(ByteBuffer b) { subscriber.onNext(List.of(b)); }
            public void onError(Throwable t) { subscriber.onError(t); }
            public void onComplete() { subscriber.onComplete(); }
        });
        return subscriber.getBody().toCompletableFuture().get(2, TimeUnit.SECONDS);
    }
}
