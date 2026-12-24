package com.tomato.live.dispatch;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface RiderRepository extends JpaRepository<RiderEntity, UUID> {
}
