package com.tomato.live.dispatch;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/dispatch")
public class DispatchController {

    private final DispatchService dispatchService;
    private final DispatchOfferRepository offerRepository;

    public DispatchController(DispatchService dispatchService, DispatchOfferRepository offerRepository) {
        this.dispatchService = dispatchService;
        this.offerRepository = offerRepository;
    }

    public record DispatchRequest(@JsonProperty("radius_km") Double radiusKm) {}

    public record OfferResponse(
            UUID id,
            @JsonProperty("order_id") UUID orderId,
            @JsonProperty("rider_id") UUID riderId,
            DispatchOfferEntity.OfferStatus status,
            @JsonProperty("distance_km") double distanceKm,
            @JsonProperty("eta_seconds") long etaSeconds,
            @JsonProperty("created_at") Instant createdAt,
            @JsonProperty("responded_at") Instant respondedAt
    ) {
        public static OfferResponse from(DispatchOfferEntity e) {
            return new OfferResponse(
                    e.getId(),
                    e.getOrderId(),
                    e.getRiderId(),
                    e.getStatus(),
                    e.getDistanceKm(),
                    e.getEtaSeconds(),
                    e.getCreatedAt(),
                    e.getRespondedAt()
            );
        }
    }

    @PostMapping("/orders/{orderId}")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('RESTAURANT','ADMIN')")
    public OfferResponse dispatchOrder(
            @PathVariable UUID orderId,
            @RequestBody(required = false) DispatchRequest req
    ) {
        double radius = (req != null && req.radiusKm() != null && req.radiusKm() > 0) ? req.radiusKm() : 10.0;
        return OfferResponse.from(dispatchService.dispatchOrder(orderId, radius));
    }

    @GetMapping("/orders/{orderId}/offers")
    public List<OfferResponse> listOffers(@PathVariable UUID orderId) {
        return offerRepository.findByOrderIdOrderByCreatedAtDesc(orderId).stream()
                .map(OfferResponse::from)
                .toList();
    }

    @PostMapping("/offers/{offerId}/accept")
    @PreAuthorize("hasRole('RIDER')")
    public OfferResponse accept(@PathVariable UUID offerId, Authentication auth) {
        UUID riderId = (UUID) auth.getPrincipal();
        return OfferResponse.from(dispatchService.acceptOffer(offerId, riderId));
    }

    @PostMapping("/offers/{offerId}/decline")
    @PreAuthorize("hasRole('RIDER')")
    public OfferResponse decline(@PathVariable UUID offerId, Authentication auth) {
        UUID riderId = (UUID) auth.getPrincipal();
        return OfferResponse.from(dispatchService.declineOffer(offerId, riderId));
    }
}
