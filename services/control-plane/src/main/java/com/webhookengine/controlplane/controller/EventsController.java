package com.webhookengine.controlplane.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

import com.webhookengine.controlplane.api.DefaultApi;
import com.webhookengine.controlplane.model.EventAccepted;
import com.webhookengine.controlplane.model.EventRequest;
import com.webhookengine.controlplane.service.EventsService;

import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
@RestController
public class EventsController implements DefaultApi {

    private final EventsService eventsService;

    @Override
    public ResponseEntity<EventAccepted> ingestEvent(String idempotencyKey, String TenantId,
            EventRequest eventRequest) {
        return new ResponseEntity<EventAccepted>(eventsService.ingestEventWithIdempotency(eventRequest),
                HttpStatus.ACCEPTED);
    }

}