package com.tomato.live.eval;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.tomato.live.auth.JwtService;
import com.tomato.live.auth.Role;
import com.tomato.live.auth.UserEntity;
import com.tomato.live.auth.UserRepository;
import com.tomato.live.common.NotFoundException;
import com.tomato.live.dispatch.RiderEntity;
import com.tomato.live.dispatch.RiderRepository;
import com.tomato.live.order.RestaurantEntity;
import com.tomato.live.order.RestaurantRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/eval")
public class EvalController {

    private final boolean evalEnabled;
    private final UserRepository userRepository;
    private final RiderRepository riderRepository;
    private final RestaurantRepository restaurantRepository;
    private final JwtService jwtService;
    private final PasswordEncoder passwordEncoder;

    public EvalController(
            @Value("${app.eval.enabled:true}") boolean evalEnabled,
            UserRepository userRepository,
            RiderRepository riderRepository,
            RestaurantRepository restaurantRepository,
            JwtService jwtService,
            PasswordEncoder passwordEncoder
    ) {
        this.evalEnabled = evalEnabled;
        this.userRepository = userRepository;
        this.riderRepository = riderRepository;
        this.restaurantRepository = restaurantRepository;
        this.jwtService = jwtService;
        this.passwordEncoder = passwordEncoder;
    }

    public record NearPoint(Double lat, Double lng) {}

    public record SeedActorsRequest(
            Integer riders,
            Integer restaurants,
            Integer customers,
            NearPoint near,
            @JsonProperty("rider_capacity") Integer riderCapacity
    ) {}

    public record ActorToken(UUID id, String token, Integer capacity) {}

    public record SeedActorsResponse(
            List<ActorToken> riders,
            List<ActorToken> restaurants,
            List<ActorToken> customers
    ) {}

    @PostMapping("/actors")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public SeedActorsResponse seedActors(@RequestBody(required = false) SeedActorsRequest req) {
        if (!evalEnabled) {
            throw new NotFoundException("Eval endpoints are disabled");
        }

        SeedActorsRequest request = req == null
                ? new SeedActorsRequest(1, 1, 1, new NearPoint(28.6139, 77.2090), 2)
                : req;

        int riderCount = Math.max(0, request.riders() == null ? 0 : request.riders());
        int restaurantCount = Math.max(0, request.restaurants() == null ? 0 : request.restaurants());
        int customerCount = Math.max(0, request.customers() == null ? 0 : request.customers());
        int capacity = Math.max(1, request.riderCapacity() == null ? 2 : request.riderCapacity());

        double baseLat = (request.near() != null && request.near().lat() != null) ? request.near().lat() : 28.6139;
        double baseLng = (request.near() != null && request.near().lng() != null) ? request.near().lng() : 77.2090;

        String defaultHash = passwordEncoder.encode("eval-pass-123");
        Instant now = Instant.now();

        List<ActorToken> riderTokens = new ArrayList<>();
        for (int i = 0; i < riderCount; i++) {
            UUID id = UUID.randomUUID();
            UserEntity user = createUser(id, "rider-" + id + "@eval.local", Role.RIDER, "Eval Rider " + (i + 1), defaultHash, now);
            userRepository.save(user);

            RiderEntity rider = new RiderEntity();
            rider.setId(id);
            rider.setCapacity(capacity);
            rider.setActiveOrders(0);
            rider.setLastLat(baseLat + (i * 0.002));
            rider.setLastLng(baseLng + (i * 0.002));
            rider.setLastSeenAt(now);
            riderRepository.save(rider);

            riderTokens.add(new ActorToken(id, jwtService.issueToken(id, Role.RIDER), capacity));
        }

        List<ActorToken> restaurantTokens = new ArrayList<>();
        for (int i = 0; i < restaurantCount; i++) {
            UUID id = UUID.randomUUID();
            UserEntity user = createUser(id, "rest-" + id + "@eval.local", Role.RESTAURANT, "Eval Kitchen " + (i + 1), defaultHash, now);
            userRepository.save(user);

            RestaurantEntity rest = new RestaurantEntity();
            rest.setId(id);
            rest.setName("Eval Kitchen " + (i + 1));
            rest.setLat(baseLat);
            rest.setLng(baseLng);
            restaurantRepository.save(rest);

            restaurantTokens.add(new ActorToken(id, jwtService.issueToken(id, Role.RESTAURANT), null));
        }

        List<ActorToken> customerTokens = new ArrayList<>();
        for (int i = 0; i < customerCount; i++) {
            UUID id = UUID.randomUUID();
            UserEntity user = createUser(id, "cust-" + id + "@eval.local", Role.CUSTOMER, "Eval Customer " + (i + 1), defaultHash, now);
            userRepository.save(user);

            customerTokens.add(new ActorToken(id, jwtService.issueToken(id, Role.CUSTOMER), null));
        }

        return new SeedActorsResponse(riderTokens, restaurantTokens, customerTokens);
    }

    private UserEntity createUser(
            UUID id,
            String email,
            Role role,
            String displayName,
            String passwordHash,
            Instant createdAt
    ) {
        UserEntity user = new UserEntity();
        user.setId(id);
        user.setEmail(email);
        user.setRole(role);
        user.setDisplayName(displayName);
        user.setPasswordHash(passwordHash);
        user.setCreatedAt(createdAt);
        return user;
    }
}
