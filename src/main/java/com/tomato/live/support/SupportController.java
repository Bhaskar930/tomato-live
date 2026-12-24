package com.tomato.live.support;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.tomato.live.common.NotFoundException;
import com.tomato.live.order.OrderEntity;
import com.tomato.live.order.OrderRepository;
import com.tomato.live.order.OrderStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@RestController
@RequestMapping("/api/support")
public class SupportController {

    private final OrderRepository orderRepository;

    public SupportController(OrderRepository orderRepository) {
        this.orderRepository = orderRepository;
    }

    public record SupportAskRequest(
            @NotNull @JsonProperty("order_id") UUID orderId,
            @NotBlank String question
    ) {}

    public record SupportAskResponse(
            @JsonProperty("order_id") UUID orderId,
            OrderStatus status,
            String answer,
            @JsonProperty("suggested_actions") List<String> suggestedActions,
            @JsonProperty("answered_at") Instant answeredAt
    ) {}

    @PostMapping("/ask")
    public SupportAskResponse ask(@Valid @RequestBody SupportAskRequest req) {
        OrderEntity order = orderRepository.findById(req.orderId())
                .orElseThrow(() -> new NotFoundException("Order not found: " + req.orderId()));

        String q = req.question().toLowerCase(Locale.ROOT);
        OrderStatus status = order.getStatus();

        String answer;
        List<String> actions;

        if (q.contains("cancel")) {
            if (status == OrderStatus.PICKED_UP || status == OrderStatus.DELIVERED || status == OrderStatus.CANCELLED) {
                answer = "Order " + order.getId() + " is currently " + status + " and can no longer be cancelled via self-serve.";
                actions = List.of("Contact support agent", "Review delivery proof");
            } else {
                answer = "Order " + order.getId() + " is in " + status + " and is still eligible for cancellation.";
                actions = List.of("POST /api/orders/" + order.getId() + "/cancel");
            }
        } else if (q.contains("where") || q.contains("eta") || q.contains("rider") || q.contains("late")) {
            String riderInfo = order.getRiderId() == null
                    ? "No rider has been assigned yet."
                    : "Assigned rider ID is " + order.getRiderId() + ".";
            answer = "Order " + order.getId() + " is in " + status + ". " + riderInfo;
            actions = List.of("GET /api/orders/" + order.getId() + "/tracking/stream");
        } else {
            answer = "Order " + order.getId() + " (amount " + order.getAmountCents() + " cents) is currently " + status + ".";
            actions = List.of("GET /api/orders/" + order.getId(), "GET /api/orders/" + order.getId() + "/tracking");
        }

        return new SupportAskResponse(order.getId(), status, answer, actions, Instant.now());
    }
}
