package com.webhookengine.controlplane.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.webhookengine.controlplane.entity.IdempotencyKeyId;
import com.webhookengine.controlplane.entity.IdempotencyKeys;

public interface IdempotencyKeysRepository
    extends JpaRepository<IdempotencyKeys, IdempotencyKeyId> {

    Optional<IdempotencyKeys> findByEventId(UUID eventId);
}
