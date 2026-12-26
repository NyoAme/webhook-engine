package com.webhookengine.controlplane.repository;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.webhookengine.controlplane.entity.OutboxEvents;

public interface OutboxEventsRepository extends JpaRepository<OutboxEvents, UUID> {
}
