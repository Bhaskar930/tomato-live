package com.tomato.live.order;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('CUSTOMER','ADMIN')")
    public OrderDtos.OrderResponse create(
            Authentication auth,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody OrderDtos.CreateOrderRequest req
    ) {
        UUID customerId = (UUID) auth.getPrincipal();
        return OrderDtos.OrderResponse.from(orderService.createOrder(customerId, idempotencyKey, req));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('CUSTOMER','ADMIN')")
    public List<OrderDtos.OrderResponse> listMine(Authentication auth) {
        UUID customerId = (UUID) auth.getPrincipal();
        return orderService.listCustomerOrders(customerId).stream()
                .map(OrderDtos.OrderResponse::from)
                .toList();
    }

    @GetMapping("/{orderId}")
    public OrderDtos.OrderResponse get(@PathVariable UUID orderId) {
        return OrderDtos.OrderResponse.from(orderService.getOrder(orderId));
    }

    @PostMapping("/{orderId}/cancel")
    public OrderDtos.OrderResponse cancel(@PathVariable UUID orderId, Authentication auth) {
        UUID actorId = (UUID) auth.getPrincipal();
        boolean isAdmin = auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
        return OrderDtos.OrderResponse.from(orderService.cancelOrder(orderId, actorId, isAdmin));
    }

    @PostMapping("/{orderId}/pickup")
    @PreAuthorize("hasRole('RIDER')")
    public OrderDtos.OrderResponse pickup(@PathVariable UUID orderId, Authentication auth) {
        UUID riderId = (UUID) auth.getPrincipal();
        return OrderDtos.OrderResponse.from(orderService.confirmPickup(orderId, riderId));
    }

    @PostMapping("/{orderId}/deliver")
    @PreAuthorize("hasRole('RIDER')")
    public OrderDtos.OrderResponse deliver(@PathVariable UUID orderId, Authentication auth) {
        UUID riderId = (UUID) auth.getPrincipal();
        return OrderDtos.OrderResponse.from(orderService.confirmDelivered(orderId, riderId));
    }
}
