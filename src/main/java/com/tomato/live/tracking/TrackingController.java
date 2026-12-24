package com.tomato.live.tracking;

import com.tomato.live.common.GeoUtils;
import com.tomato.live.common.NotFoundException;
import com.tomato.live.dispatch.RiderEntity;
import com.tomato.live.dispatch.RiderRepository;
import com.tomato.live.order.OrderEntity;
import com.tomato.live.order.OrderRepository;
import com.tomato.live.order.RestaurantEntity;
import com.tomato.live.order.RestaurantRepository;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.UUID;

@RestController
@RequestMapping("/api/orders/{orderId}/tracking")
public class TrackingController {

    private final OrderRepository orderRepository;
    private final RestaurantRepository restaurantRepository;
    private final RiderRepository riderRepository;
    private final TrackingStreamService streamService;

    public TrackingController(
            OrderRepository orderRepository,
            RestaurantRepository restaurantRepository,
            RiderRepository riderRepository,
            TrackingStreamService streamService
    ) {
        this.orderRepository = orderRepository;
        this.restaurantRepository = restaurantRepository;
        this.riderRepository = riderRepository;
        this.streamService = streamService;
    }

    @GetMapping
    public TrackingStreamService.TrackingSnapshot snapshot(@PathVariable UUID orderId) {
        return buildSnapshot(orderId);
    }

    @GetMapping(path = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(@PathVariable UUID orderId) {
        TrackingStreamService.TrackingSnapshot initial = buildSnapshot(orderId);
        return streamService.subscribe(orderId, initial);
    }

    private TrackingStreamService.TrackingSnapshot buildSnapshot(UUID orderId) {
        OrderEntity order = orderRepository.findById(orderId)
                .orElseThrow(() -> new NotFoundException("Order not found: " + orderId));

        RestaurantEntity restaurant = restaurantRepository.findById(order.getRestaurantId()).orElse(null);
        RiderEntity rider = order.getRiderId() == null
                ? null
                : riderRepository.findById(order.getRiderId()).orElse(null);

        Double riderLat = rider != null ? rider.getLastLat() : null;
        Double riderLng = rider != null ? rider.getLastLng() : null;

        long etaSeconds = 0;
        if (riderLat != null && riderLng != null) {
            double targetLat = order.getDropoffLat();
            double targetLng = order.getDropoffLng();
            if (restaurant != null && order.getStatus().name().equals("ASSIGNED")) {
                targetLat = restaurant.getLat();
                targetLng = restaurant.getLng();
            }
            double km = GeoUtils.haversineKm(riderLat, riderLng, targetLat, targetLng);
            etaSeconds = GeoUtils.estimateEtaSeconds(km, 120);
        }

        return new TrackingStreamService.TrackingSnapshot(
                order.getId(),
                order.getStatus(),
                order.getRiderId(),
                riderLat,
                riderLng,
                etaSeconds,
                order.getUpdatedAt()
        );
    }
}
