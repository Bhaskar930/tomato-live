package com.tomato.live.payment;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tomato.live.order.OrderService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/payments")
public class PaymentWebhookController {

    private final HmacSignatureVerifier verifier;
    private final WebhookEventRepository webhookEventRepository;
    private final OrderService orderService;
    private final ObjectMapper objectMapper;

    public PaymentWebhookController(
            HmacSignatureVerifier verifier,
            WebhookEventRepository webhookEventRepository,
            OrderService orderService,
            ObjectMapper objectMapper
    ) {
        this.verifier = verifier;
        this.webhookEventRepository = webhookEventRepository;
        this.orderService = orderService;
        this.objectMapper = objectMapper;
    }

    @PostMapping("/webhook")
    @Transactional
    public ResponseEntity<?> handleWebhook(
            @RequestHeader(value = "X-Signature-HMAC-SHA256", required = false) String signature,
            @RequestBody String rawBody
    ) throws Exception {
        if (!verifier.verify(rawBody, signature)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("code", "INVALID_SIGNATURE", "message", "Webhook HMAC signature verification failed"));
        }

        JsonNode root = objectMapper.readTree(rawBody);
        String eventId = root.path("event_id").asText(null);
        String eventType = root.path("event_type").asText("payment.succeeded");
        String orderIdStr = root.path("order_id").asText(null);

        if (eventId == null || eventId.isBlank() || orderIdStr == null || orderIdStr.isBlank()) {
            return ResponseEntity.badRequest()
                    .body(Map.of("code", "BAD_WEBHOOK", "message", "event_id and order_id are required"));
        }

        if (webhookEventRepository.existsById(eventId)) {
            return ResponseEntity.ok(Map.of("status", "duplicate_ignored", "event_id", eventId));
        }

        UUID orderId = UUID.fromString(orderIdStr);
        if ("payment.succeeded".equals(eventType)) {
            orderService.markPaid(orderId);
        }

        WebhookEventEntity record = new WebhookEventEntity();
        record.setEventId(eventId);
        record.setEventType(eventType);
        record.setProcessedAt(Instant.now());
        webhookEventRepository.save(record);

        return ResponseEntity.ok(Map.of("status", "processed", "event_id", eventId, "order_id", orderId));
    }
}
