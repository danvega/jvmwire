package dev.jvmwire.events;

import dev.jvmwire.config.AppProperties;
import dev.jvmwire.domain.ArticleView;
import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@Component
public class LiveUpdateHub {

    private static final Logger log = LoggerFactory.getLogger(LiveUpdateHub.class);

    private final List<SseEmitter> emitters = new CopyOnWriteArrayList<>();
    private final Deque<BufferedEvent> replayBuffer = new ConcurrentLinkedDeque<>();
    private final AtomicLong eventSeq = new AtomicLong(0);
    private final int maxBufferSize;

    public LiveUpdateHub(AppProperties properties) {
        this.maxBufferSize = Math.max(20, properties.live().replayBufferSize());
    }

    public record BufferedEvent(long id, ArticleView article) {}

    public SseEmitter subscribe(String lastEventIdHeader) {
        SseEmitter emitter = new SseEmitter(0L);
        emitters.add(emitter);

        emitter.onCompletion(() -> emitters.remove(emitter));
        emitter.onTimeout(() -> emitters.remove(emitter));
        emitter.onError(ex -> emitters.remove(emitter));

        try {
            emitter.send(SseEmitter.event()
                    .name("connected")
                    .data(new ConnectionPayload(eventSeq.get(), emitters.size(), Instant.now().toString())));

            long lastSeen = parseLastEventId(lastEventIdHeader);
            if (lastSeen > 0) {
                List<BufferedEvent> missed = new ArrayList<>();
                for (BufferedEvent evt : replayBuffer) {
                    if (evt.id() > lastSeen) {
                        missed.add(evt);
                    }
                }
                for (BufferedEvent evt : missed) {
                    emitter.send(SseEmitter.event()
                            .id(String.valueOf(evt.id()))
                            .name("article")
                            .data(evt.article()));
                }
            }
        } catch (IOException e) {
            emitters.remove(emitter);
        }

        return emitter;
    }

    @EventListener
    public void onNewArticles(NewArticlesEvent event) {
        if (event.articles() == null || event.articles().isEmpty()) {
            return;
        }
        List<BufferedEvent> batch = new ArrayList<>();
        for (ArticleView article : event.articles()) {
            long id = eventSeq.incrementAndGet();
            BufferedEvent buffered = new BufferedEvent(id, article);
            replayBuffer.addLast(buffered);
            while (replayBuffer.size() > maxBufferSize) {
                replayBuffer.pollFirst();
            }
            batch.add(buffered);
        }

        if (emitters.isEmpty()) {
            return;
        }

        List<SseEmitter> dead = new ArrayList<>();
        for (SseEmitter emitter : emitters) {
            try {
                for (BufferedEvent buffered : batch) {
                    emitter.send(SseEmitter.event()
                            .id(String.valueOf(buffered.id()))
                            .name("article")
                            .data(buffered.article()));
                }
            } catch (Exception e) {
                dead.add(emitter);
            }
        }
        if (!dead.isEmpty()) {
            emitters.removeAll(dead);
            log.debug("Removed {} disconnected SSE clients", dead.size());
        }
    }

    @Scheduled(fixedRateString = "${jvmwire.live.heartbeat-interval:25s}")
    public void sendHeartbeat() {
        if (emitters.isEmpty()) {
            return;
        }
        String payload = "{\"ts\":\"" + Instant.now() + "\",\"clients\":" + emitters.size() + "}";
        List<SseEmitter> dead = new ArrayList<>();
        for (SseEmitter emitter : emitters) {
            try {
                emitter.send(SseEmitter.event().name("heartbeat").data(payload));
            } catch (Exception e) {
                dead.add(emitter);
            }
        }
        emitters.removeAll(dead);
    }

    public int connectedClients() {
        return emitters.size();
    }

    private long parseLastEventId(String header) {
        if (header == null || header.isBlank()) {
            return -1L;
        }
        try {
            return Long.parseLong(header.trim());
        } catch (NumberFormatException e) {
            return -1L;
        }
    }

    public record ConnectionPayload(long latestEventId, int connectedClients, String serverTime) {}
}
