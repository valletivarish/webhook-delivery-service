package com.varish.webhooks.common;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * Pushes changes to dashboards over Server-Sent Events.
 * ponytail: only reaches browsers connected to this instance. With more than one instance,
 * fan the updates out through Redis pub/sub or a Kafka topic first.
 */
@Component
public class LiveUpdates {

    private final List<SseEmitter> emitters = new CopyOnWriteArrayList<>();

    public SseEmitter subscribe() {
        SseEmitter emitter = new SseEmitter(0L);
        emitters.add(emitter);
        emitter.onCompletion(() -> emitters.remove(emitter));
        emitter.onTimeout(() -> emitters.remove(emitter));
        emitter.onError(e -> emitters.remove(emitter));
        // Nothing reaches the browser until the first write, so say hello straight away.
        try {
            emitter.send(SseEmitter.event().name("connected").data(""));
        } catch (IOException e) {
            emitters.remove(emitter);
        }
        return emitter;
    }

    public void send(String name, Object data) {
        for (SseEmitter emitter : emitters) {
            try {
                emitter.send(SseEmitter.event().name(name).data(data));
            } catch (IOException | IllegalStateException e) {
                emitters.remove(emitter);
            }
        }
    }

    // Without traffic a dead connection is only noticed on the next write, so write something.
    @Scheduled(fixedRate = 20_000)
    void heartbeat() {
        send("ping", "");
    }
}
