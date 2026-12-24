package com.tomato.live.location;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.tomato.live.common.NotFoundException;
import com.tomato.live.dispatch.RiderEntity;
import com.tomato.live.dispatch.RiderRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.data.geo.Point;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/riders")
public class LocationController {

    public static final String RIDERS_GEO_KEY = "tomato:riders:geo";

    private final RiderRepository riderRepository;
    private final StringRedisTemplate redisTemplate;

    public LocationController(RiderRepository riderRepository, StringRedisTemplate redisTemplate) {
        this.riderRepository = riderRepository;
        this.redisTemplate = redisTemplate;
    }

    public record LocationUpdateRequest(
            @NotNull Double lat,
            @NotNull Double lng,
            Double heading,
            Double speed
    ) {}

    public record LocationResponse(
            @JsonProperty("rider_id") UUID riderId,
            double lat,
            double lng,
            @JsonProperty("updated_at") Instant updatedAt
    ) {}

    @PostMapping("/location")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @PreAuthorize("hasRole('RIDER')")
    @Transactional
    public LocationResponse updateLocation(
            Authentication auth,
            @Valid @RequestBody LocationUpdateRequest req
    ) {
        UUID riderId = (UUID) auth.getPrincipal();
        RiderEntity rider = riderRepository.findById(riderId)
                .orElseThrow(() -> new NotFoundException("Rider not found: " + riderId));

        Instant now = Instant.now();
        rider.setLastLat(req.lat());
        rider.setLastLng(req.lng());
        rider.setLastSeenAt(now);
        riderRepository.save(rider);

        // Redis GEOADD expects (longitude, latitude)
        redisTemplate.opsForGeo().add(RIDERS_GEO_KEY, new Point(req.lng(), req.lat()), riderId.toString());
        redisTemplate.opsForHash().putAll(
                "tomato:rider:meta:" + riderId,
                Map.of(
                        "lat", String.valueOf(req.lat()),
                        "lng", String.valueOf(req.lng()),
                        "updated_at", now.toString()
                )
        );

        return new LocationResponse(riderId, req.lat(), req.lng(), now);
    }
}
