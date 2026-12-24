package com.tomato.live.order;

import com.tomato.live.common.ConflictException;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

public final class OrderStateMachine {

    private static final Map<OrderStatus, Set<OrderStatus>> ALLOWED = new EnumMap<>(OrderStatus.class);

    static {
        ALLOWED.put(OrderStatus.CREATED, EnumSet.of(OrderStatus.PAYMENT_PENDING, OrderStatus.PAID, OrderStatus.CANCELLED));
        ALLOWED.put(OrderStatus.PAYMENT_PENDING, EnumSet.of(OrderStatus.PAID, OrderStatus.CANCELLED));
        ALLOWED.put(OrderStatus.PAID, EnumSet.of(OrderStatus.DISPATCHING, OrderStatus.ASSIGNED, OrderStatus.CANCELLED));
        ALLOWED.put(OrderStatus.DISPATCHING, EnumSet.of(OrderStatus.ASSIGNED, OrderStatus.CANCELLED));
        ALLOWED.put(OrderStatus.ASSIGNED, EnumSet.of(OrderStatus.PICKED_UP, OrderStatus.DISPATCHING, OrderStatus.CANCELLED));
        ALLOWED.put(OrderStatus.PICKED_UP, EnumSet.of(OrderStatus.DELIVERED));
        ALLOWED.put(OrderStatus.DELIVERED, EnumSet.noneOf(OrderStatus.class));
        ALLOWED.put(OrderStatus.CANCELLED, EnumSet.noneOf(OrderStatus.class));
    }

    private OrderStateMachine() {
    }

    public static void assertTransition(OrderStatus current, OrderStatus next) {
        if (current == next) {
            return;
        }
        Set<OrderStatus> targets = ALLOWED.getOrDefault(current, Set.of());
        if (!targets.contains(next)) {
            throw new ConflictException("Invalid order transition: " + current + " -> " + next);
        }
    }
}
