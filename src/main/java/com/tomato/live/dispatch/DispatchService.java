package com.tomato.live.dispatch;

import com.tomato.live.common.ConflictException;
import com.tomato.live.common.GeoUtils;
import com.tomato.live.common.NotFoundException;
import com.tomato.live.location.LocationController;
import com.tomato.live.order.*;
import org.springframework.data.geo.*;
import org.springframework.data.redis.connection.RedisGeoCommands;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;

@Service
public class DispatchService {

    private final OrderRepository orderRepository;
    private final RestaurantRepository restaurantRepository;
    private final RiderRepository riderRepository;
    private final DispatchOfferRepository offerRepository;
    private final StringRedisTemplate redisTemplate;

    public DispatchService(
            OrderRepository orderRepository,
            RestaurantRepository restaurantRepository,
            RiderRepository riderRepository,
            DispatchOfferRepository offerRepository,
            StringRedisTemplate redisTemplate
    ) {
        this.orderRepository = orderRepository;
        this.restaurantRepository = restaurantRepository;
        this.riderRepository = riderRepository;
        this.offerRepository = offerRepository;
        this.redisTemplate = redisTemplate;
    }

    @Transactional
    public DispatchOfferEntity dispatchOrder(UUID orderId, double radiusKm) {
        OrderEntity order = orderRepository.findById(orderId)
                .orElseThrow(() -> new NotFoundException("Order not found: " + orderId));

        if (order.getStatus().isTerminal()) {
            throw new ConflictException("Cannot dispatch order in terminal state: " + order.getStatus());
        }

        RestaurantEntity restaurant = restaurantRepository.findById(order.getRestaurantId())
                .orElseThrow(() -> new NotFoundException("Restaurant not found: " + order.getRestaurantId()));

        List<UUID> candidateIds = findNearbyRiderIds(restaurant.getLat(), restaurant.getLng(), radiusKm);

        RiderEntity chosen = null;
        double bestScore = Double.MAX_VALUE;
        double bestDistKm = 0.0;

        for (UUID riderId : candidateIds) {
            RiderEntity rider = riderRepository.findById(riderId).orElse(null);
            if (rider == null || rider.getActiveOrders() >= rider.getCapacity()) {
                continue;
            }
            double rLat = rider.getLastLat() != null ? rider.getLastLat() : restaurant.getLat();
            double rLng = rider.getLastLng() != null ? rider.getLastLng() : restaurant.getLng();
            double distKm = GeoUtils.haversineKm(rLat, rLng, restaurant.getLat(), restaurant.getLng());
            double loadPenalty = (double) rider.getActiveOrders() / Math.max(1, rider.getCapacity());
            double score = distKm * (1.0 + loadPenalty);
            if (score < bestScore) {
                bestScore = score;
                bestDistKm = distKm;
                chosen = rider;
            }
        }

        if (chosen == null) {
            throw new ConflictException("No eligible riders with spare capacity within " + radiusKm + " km");
        }

        OrderStateMachine.assertTransition(order.getStatus(), OrderStatus.DISPATCHING);
        order.setStatus(OrderStatus.DISPATCHING);
        order.setUpdatedAt(Instant.now());
        orderRepository.save(order);

        DispatchOfferEntity offer = new DispatchOfferEntity();
        offer.setId(UUID.randomUUID());
        offer.setOrderId(order.getId());
        offer.setRiderId(chosen.getId());
        offer.setStatus(DispatchOfferEntity.OfferStatus.PENDING);
        offer.setDistanceKm(bestDistKm);
        offer.setEtaSeconds(GeoUtils.estimateEtaSeconds(bestDistKm, 180));
        offer.setCreatedAt(Instant.now());

        return offerRepository.save(offer);
    }

    @Transactional
    public DispatchOfferEntity acceptOffer(UUID offerId, UUID riderId) {
        DispatchOfferEntity offer = offerRepository.findById(offerId)
                .orElseThrow(() -> new NotFoundException("Offer not found: " + offerId));

        if (!offer.getRiderId().equals(riderId)) {
            throw new AccessDeniedException("Offer belongs to another rider");
        }
        if (offer.getStatus() != DispatchOfferEntity.OfferStatus.PENDING) {
            throw new ConflictException("Offer is no longer pending: " + offer.getStatus());
        }

        RiderEntity rider = riderRepository.findById(riderId)
                .orElseThrow(() -> new NotFoundException("Rider not found: " + riderId));
        if (rider.getActiveOrders() >= rider.getCapacity()) {
            throw new ConflictException("Rider is at maximum capacity");
        }

        OrderEntity order = orderRepository.findById(offer.getOrderId())
                .orElseThrow(() -> new NotFoundException("Order not found: " + offer.getOrderId()));
        OrderStateMachine.assertTransition(order.getStatus(), OrderStatus.ASSIGNED);

        Instant now = Instant.now();
        offer.setStatus(DispatchOfferEntity.OfferStatus.ACCEPTED);
        offer.setRespondedAt(now);
        offerRepository.save(offer);

        rider.setActiveOrders(rider.getActiveOrders() + 1);
        riderRepository.save(rider);

        order.setRiderId(riderId);
        order.setStatus(OrderStatus.ASSIGNED);
        order.setUpdatedAt(now);
        orderRepository.save(order);

        return offer;
    }

    @Transactional
    public DispatchOfferEntity declineOffer(UUID offerId, UUID riderId) {
        DispatchOfferEntity offer = offerRepository.findById(offerId)
                .orElseThrow(() -> new NotFoundException("Offer not found: " + offerId));

        if (!offer.getRiderId().equals(riderId)) {
            throw new AccessDeniedException("Offer belongs to another rider");
        }
        if (offer.getStatus() != DispatchOfferEntity.OfferStatus.PENDING) {
            throw new ConflictException("Offer is no longer pending: " + offer.getStatus());
        }

        offer.setStatus(DispatchOfferEntity.OfferStatus.DECLINED);
        offer.setRespondedAt(Instant.now());
        return offerRepository.save(offer);
    }

    private List<UUID> findNearbyRiderIds(double lat, double lng, double radiusKm) {
        List<UUID> ids = new ArrayList<>();
        try {
            GeoResults<RedisGeoCommands.GeoLocation<String>> results = redisTemplate.opsForGeo().radius(
                    LocationController.RIDERS_GEO_KEY,
                    new Circle(new Point(lng, lat), new Distance(radiusKm, Metrics.KILOMETERS))
            );
            if (results != null) {
                for (GeoResult<RedisGeoCommands.GeoLocation<String>> r : results) {
                    try {
                        ids.add(UUID.fromString(r.getContent().getName()));
                    } catch (IllegalArgumentException ignored) {
                    }
                }
            }
        } catch (Exception ignored) {
            // Fallback to DB scan when Redis is unreachable during offline edits
        }

        if (ids.isEmpty()) {
            for (RiderEntity r : riderRepository.findAll()) {
                ids.add(r.getId());
            }
        }
        return ids;
    }
}
