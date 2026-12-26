package com.webhookengine.controlplane.dao;

import com.webhookengine.controlplane.entity.Events;
import com.webhookengine.controlplane.entity.IdempotencyKeyId;
import com.webhookengine.controlplane.entity.IdempotencyKeys;
import com.webhookengine.controlplane.entity.OutboxEvents;
import com.webhookengine.controlplane.model.EventRequest;
import com.webhookengine.controlplane.repository.EventsRepository;
import com.webhookengine.controlplane.repository.IdempotencyKeysRepository;
import com.webhookengine.controlplane.repository.OutboxEventsRepository;

import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.ObjectMapper;

@RequiredArgsConstructor
@Repository
public class EventsDao {

    private final OutboxEventsRepository outboxEventsRepository;
    private final EventsRepository eventsRepository;
    private final IdempotencyKeysRepository idempotencyKeysRepository;

    @Transactional
    public Events createEvent(EventRequest eventRequest, String tenantId, IdempotencyKeyId idempotencyKeyId) {
        var mapper = new ObjectMapper();

        var event = new Events();
        event.setEventType(eventRequest.getEventType());
        event.setPayload(mapper.valueToTree(eventRequest.getPayload()));
        event.setTenantId(tenantId);
        eventsRepository.saveAndFlush(event);

        var outbox = new OutboxEvents();
        outbox.setEventId(event.getEventId());
        outbox.setPayload(event.getPayload());
        outbox.setTenantId(tenantId);
        outboxEventsRepository.saveAndFlush(outbox);

        var idempotency = new IdempotencyKeys();
        idempotency.setEventId(event.getEventId());
        idempotency.setId(idempotencyKeyId);
        idempotencyKeysRepository.saveAndFlush(idempotency);

        return event;
    }
}
