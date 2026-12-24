package com.tomato.live.order;

public enum OrderStatus {
    CREATED,
    PAYMENT_PENDING,
    PAID,
    DISPATCHING,
    ASSIGNED,
    PICKED_UP,
    DELIVERED,
    CANCELLED;

    public boolean isTerminal() {
        return this == DELIVERED || this == CANCELLED;
    }
}
