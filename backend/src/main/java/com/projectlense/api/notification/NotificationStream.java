package com.projectlense.api.notification;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import java.io.IOException;
import java.util.Collection;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Component
class NotificationStream {
    private final ConcurrentHashMap<String, Set<SseEmitter>> connections = new ConcurrentHashMap<>();

    SseEmitter connect(String userId) {
        // Reconnect periodically so the server rechecks the session and portal access.
        SseEmitter emitter = new SseEmitter(75_000L);
        connections.compute(userId, (id, existing) -> {
            Set<SseEmitter> emitters = existing == null ? ConcurrentHashMap.newKeySet() : existing;
            emitters.add(emitter);
            return emitters;
        });
        emitter.onCompletion(() -> remove(userId, emitter));
        emitter.onTimeout(emitter::complete);
        emitter.onError(error -> remove(userId, emitter));
        send(userId, emitter, SseEmitter.event().name("notifications").data("refresh"));
        return emitter;
    }

    void refresh(Collection<String> recipients) {
        for (String id : recipients) {
            Set<SseEmitter> emitters = connections.get(id);
            if (emitters != null)
                emitters.forEach(emitter -> send(id, emitter, SseEmitter.event().name("notifications").data("refresh")));
        }
    }

    @Scheduled(fixedDelay = 20_000)
    void heartbeat() {
        connections.forEach((id, emitters) ->
                emitters.forEach(emitter -> send(id, emitter, SseEmitter.event().comment("heartbeat"))));
    }

    private void send(String id, SseEmitter emitter, SseEmitter.SseEventBuilder event) {
        try {
            emitter.send(event);
        } catch (IOException | IllegalStateException error) {
            remove(id, emitter);
            emitter.complete();
        }
    }

    private void remove(String id, SseEmitter emitter) {
        connections.computeIfPresent(id, (key, emitters) -> {
            emitters.remove(emitter);
            return emitters.isEmpty() ? null : emitters;
        });
    }
}
