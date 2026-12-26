package com.webhookengine.controlplane.service;

import com.webhookengine.controlplane.dao.EventsDao;
import com.webhookengine.controlplane.repository.EventsRepository;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import com.webhookengine.controlplane.entity.IdempotencyKeyId;
import com.webhookengine.controlplane.model.EventAccepted;
import com.webhookengine.controlplane.model.EventRequest;
import com.webhookengine.controlplane.model.EventAccepted.StatusEnum;
import com.webhookengine.controlplane.repository.IdempotencyKeysRepository;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.val;
import lombok.extern.slf4j.Slf4j;
import java.sql.SQLException;

@RequiredArgsConstructor
@Slf4j
@Service
public class EventsService {
    private final EventsRepository eventsRepository;
    private final IdempotencyKeysRepository idempotencyKeysRepository;
    private final EventsDao eventsDao;
    private final HttpServletRequest request;

    public EventAccepted ingestEventWithIdempotency(EventRequest eventRequest) {
        val tenantId = request.getHeader("X-TenantId");
        val idempotencyKey = request.getHeader("Idempotency-Key");

        val idempotencyKeyId = new IdempotencyKeyId();
        idempotencyKeyId.setIdempotencyKey(idempotencyKey);
        idempotencyKeyId.setTenantId(tenantId);

        val savedKey = idempotencyKeysRepository.findById(idempotencyKeyId);
        if (savedKey.isPresent()) {
            val existingEvent = eventsRepository.findById(savedKey.get().getEventId());

            val priorResult = new EventAccepted();
            priorResult.setEventId(existingEvent.get().getEventId());
            priorResult.setStatus(StatusEnum.ACCEPTED);

            return priorResult;
        }

        try {
            val event = eventsDao.createEvent(eventRequest, tenantId, idempotencyKeyId);

            val result = new EventAccepted();
            result.setEventId(event.getEventId());
            result.setStatus(StatusEnum.ACCEPTED);

            return result;
        } catch (DataIntegrityViolationException exception) {
            if (!isIdempotencyKeyConstraintViolation(exception)) {
                throw exception;
            }

            val racedKey = idempotencyKeysRepository.findById(idempotencyKeyId);
            if (racedKey.isPresent()) {
                val existingEvent = eventsRepository.findById(racedKey.get().getEventId());
                if (existingEvent.isPresent()) {
                    val priorResult = new EventAccepted();
                    priorResult.setEventId(existingEvent.get().getEventId());
                    priorResult.setStatus(StatusEnum.ACCEPTED);
                    return priorResult;
                }
            }

            throw exception;
        }
    }

    private boolean isIdempotencyKeyConstraintViolation(Throwable exception) {
        for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
            if (cause instanceof ConstraintViolationException constraintViolation) {
                if ("idempotency_keys_pkey".equals(constraintViolation.getConstraintName())) {
                    return true;
                }
            }
            if (cause instanceof SQLException sqlException
                    && "23505".equals(sqlException.getSQLState())) {
                return sqlException.getMessage() != null
                        && sqlException.getMessage().contains("idempotency_keys_pkey");
            }
        }
        return false;
    }
}
