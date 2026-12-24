package com.tomato.live.order;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.time.Instant;
import java.util.UUID;

public final class OrderDtos {

    private OrderDtos() {
    }

    public record CreateOrderRequest(
            @NotNull @JsonProperty("restaurant_id") UUID restaurantId,
            @Positive @JsonProperty("amount_cents") long amountCents,
            @JsonProperty("dropoff_lat") Double dropoffLat,
            @JsonProperty("dropoff_lng") Double dropoffLng
    ) {}

    public record OrderResponse(
            UUID id,
            @JsonProperty("customer_id") UUID customerId,
            @JsonProperty("restaurant_id") UUID restaurantId,
            @JsonProperty("rider_id") UUID riderId,
            OrderStatus status,
            @JsonProperty("amount_cents") long amountCents,
            @JsonProperty("dropoff_lat") double dropoffLat,
            @JsonProperty("dropoff_lng") double dropoffLng,
            @JsonProperty("created_at") Instant createdAt,
            @JsonProperty("updated_at") Instant updatedAt
    ) {
        public static OrderResponse from(OrderEntity e) {
            return new OrderResponse(
                    e.getId(),
                    e.getCustomerId(),
                    e.getRestaurantId(),
                    e.getRiderId(),
                    e.getStatus(),
                    e.getAmountCents(),
                    e.getDropoffLat(),
                    e.getDropoffLng(),
                    e.getCreatedAt(),
                    e.getUpdatedAt()
            );
        }
    }
}
