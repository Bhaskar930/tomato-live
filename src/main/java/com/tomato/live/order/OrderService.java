package com.tomato.live.order;

import com.tomato.live.common.ConflictException;
import com.tomato.live.common.NotFoundException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class OrderService {

    private final OrderRepository orderRepository;
    private final RestaurantRepository restaurantRepository;

    public OrderService(OrderRepository orderRepository, RestaurantRepository restaurantRepository) {
        this.orderRepository = orderRepository;
        this.restaurantRepository = restaurantRepository;
    }

    @Transactional
    public OrderEntity createOrder(UUID customerId, String idempotencyKey, OrderDtos.CreateOrderRequest req) {
        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            var existing = orderRepository.findByIdempotencyKey(idempotencyKey.trim());
            if (existing.isPresent()) {
                return existing.get();
            }
        }

        RestaurantEntity restaurant = restaurantRepository.findById(req.restaurantId())
                .orElseThrow(() -> new NotFoundException("Restaurant not found: " + req.restaurantId()));

        Instant now = Instant.now();
        OrderEntity order = new OrderEntity();
        order.setId(UUID.randomUUID());
        order.setCustomerId(customerId);
        order.setRestaurantId(restaurant.getId());
        order.setStatus(OrderStatus.CREATED);
        order.setAmountCents(req.amountCents());
        order.setDropoffLat(req.dropoffLat() != null ? req.dropoffLat() : restaurant.getLat() + 0.01);
        order.setDropoffLng(req.dropoffLng() != null ? req.dropoffLng() : restaurant.getLng() + 0.01);
        order.setIdempotencyKey((idempotencyKey == null || idempotencyKey.isBlank()) ? null : idempotencyKey.trim());
        order.setCreatedAt(now);
        order.setUpdatedAt(now);

        return orderRepository.save(order);
    }

    @Transactional(readOnly = true)
    public OrderEntity getOrder(UUID orderId) {
        return orderRepository.findById(orderId)
                .orElseThrow(() -> new NotFoundException("Order not found: " + orderId));
    }

    @Transactional(readOnly = true)
    public List<OrderEntity> listCustomerOrders(UUID customerId) {
        return orderRepository.findByCustomerIdOrderByCreatedAtDesc(customerId);
    }

    @Transactional
    public OrderEntity cancelOrder(UUID orderId, UUID actorId, boolean isAdmin) {
        OrderEntity order = getOrder(orderId);
        if (!isAdmin && !order.getCustomerId().equals(actorId)) {
            throw new AccessDeniedException("Only the order owner or admin can cancel this order");
        }
        if (order.getStatus() == OrderStatus.PICKED_UP || order.getStatus() == OrderStatus.DELIVERED) {
            throw new ConflictException("Cannot cancel an order in state " + order.getStatus());
        }
        OrderStateMachine.assertTransition(order.getStatus(), OrderStatus.CANCELLED);
        order.setStatus(OrderStatus.CANCELLED);
        order.setUpdatedAt(Instant.now());
        return orderRepository.save(order);
    }

    @Transactional
    public OrderEntity markPaid(UUID orderId) {
        OrderEntity order = getOrder(orderId);
        if (order.getStatus() == OrderStatus.PAID) {
            return order;
        }
        OrderStateMachine.assertTransition(order.getStatus(), OrderStatus.PAID);
        order.setStatus(OrderStatus.PAID);
        order.setUpdatedAt(Instant.now());
        return orderRepository.save(order);
    }

    @Transactional
    public OrderEntity confirmPickup(UUID orderId, UUID riderId) {
        OrderEntity order = getOrder(orderId);
        if (order.getRiderId() == null || !order.getRiderId().equals(riderId)) {
            throw new AccessDeniedException("Order is not assigned to this rider");
        }
        OrderStateMachine.assertTransition(order.getStatus(), OrderStatus.PICKED_UP);
        order.setStatus(OrderStatus.PICKED_UP);
        order.setUpdatedAt(Instant.now());
        return orderRepository.save(order);
    }

    @Transactional
    public OrderEntity confirmDelivered(UUID orderId, UUID riderId) {
        OrderEntity order = getOrder(orderId);
        if (order.getRiderId() == null || !order.getRiderId().equals(riderId)) {
            throw new AccessDeniedException("Order is not assigned to this rider");
        }
        OrderStateMachine.assertTransition(order.getStatus(), OrderStatus.DELIVERED);
        order.setStatus(OrderStatus.DELIVERED);
        order.setUpdatedAt(Instant.now());
        return orderRepository.save(order);
    }
}
