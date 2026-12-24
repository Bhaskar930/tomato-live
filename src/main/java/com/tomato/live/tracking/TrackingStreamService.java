package com.tomato.live.tracking;

import com.tomato.live.order.OrderEntity;
import com.tomato.live.order.OrderStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

@Service
public class TrackingStreamService {

    private static final long EMITTER_TIMEOUT_MS = 10 * 60 * 1000L;

    private final Map<UUID, CopyOnWriteArrayList<SseEmitter>> emittersByOrder = new ConcurrentHashMap<>();

    public record TrackingSnapshot(
            UUID orderId,
            OrderStatus status,
            UUID riderId,
            Double riderLat,
            Double riderLng,
            long etaSeconds,
            Instant updatedAt
    ) {}

    public SseEmitter subscribe(UUID orderId, TrackingSnapshot initialSnapshot) {
        SseEmitter emitter = new SseEmitter(EMITTER_TIMEOUT_MS);
        emittersByOrder.computeIfAbsent(orderId, k -> new CopyOnWriteArrayList<>()).add(emitter);

        Runnable cleanup = () -> {
            CopyOnWriteArrayList<SseEmitter> list = emittersByOrder.get(orderId);
            if (list != null) {
                list.remove(emitter);
                if (list.isEmpty()) {
                    emittersByOrder.remove(orderId, list);
                }
            }
        };

        emitter.onCompletion(cleanup);
        emitter.onTimeout(cleanup);
        emitter.onError(ex -> cleanup.run());

        try {
            emitter.send(SseEmitter.event()
                    .name("order-status")
                    .data(initialSnapshot));
        } catch (IOException ex) {
            cleanup.run();
        }

        return emitter;
    }

    public void publish(OrderEntity order, Double riderLat, Double riderLng, long etaSeconds) {
        List<SseEmitter> emitters = emittersByOrder.get(order.getId());
        if (emitters == null || emitters.isEmpty()) {
            return;
        }

        TrackingSnapshot payload = new TrackingSnapshot(
                order.getId(),
                order.getStatus(),
                order.getRiderId(),
                riderLat,
                riderLng,
                etaSeconds,
                order.getUpdatedAt()
        );

        for (SseEmitter emitter : emitters) {
            try {
                emitter.send(SseEmitter.event()
                        .name("order-status")
                        .data(payload));
            } catch (IOException ex) {
                emitter.complete();
                emitters.remove(emitter);
            }
        }
    }
}
