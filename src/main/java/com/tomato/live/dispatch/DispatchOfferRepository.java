package com.tomato.live.dispatch;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface DispatchOfferRepository extends JpaRepository<DispatchOfferEntity, UUID> {
    List<DispatchOfferEntity> findByOrderIdOrderByCreatedAtDesc(UUID orderId);
    List<DispatchOfferEntity> findByRiderIdAndStatus(UUID riderId, DispatchOfferEntity.OfferStatus status);
}
