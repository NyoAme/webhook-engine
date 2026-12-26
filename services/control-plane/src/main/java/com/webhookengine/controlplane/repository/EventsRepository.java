package com.webhookengine.controlplane.repository;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.webhookengine.controlplane.entity.Events;

public interface EventsRepository extends JpaRepository<Events, UUID> {
}
