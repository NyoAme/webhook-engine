package com.webhookengine.controlplane.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.webhookengine.controlplane.entity.Events;
import com.webhookengine.controlplane.entity.IdempotencyKeyId;
import com.webhookengine.controlplane.entity.IdempotencyKeys;
import com.webhookengine.controlplane.repository.EventsRepository;
import com.webhookengine.controlplane.repository.IdempotencyKeysRepository;
import com.webhookengine.controlplane.repository.OutboxEventsRepository;
import com.webhookengine.controlplane.service.EventsService;
import com.webhookengine.controlplane.dao.EventsDao;

@WebMvcTest(EventsController.class)
@Import({ EventsService.class, EventsDao.class })
class EventsControllerTest {

        @Autowired
        private MockMvc mockMvc;

        @MockitoBean
        private EventsRepository eventsRepository;

        @MockitoBean
        private OutboxEventsRepository outboxEventsRepository;

        @MockitoBean
        private IdempotencyKeysRepository idempotencyKeysRepository;

        @Test
        void ingestEvent_persistsAcceptedEventAndReturnsAcceptedResponse() throws Exception {
                UUID eventId = UUID.randomUUID();
                when(idempotencyKeysRepository.findById(any(IdempotencyKeyId.class))).thenReturn(Optional.empty());
                when(eventsRepository.saveAndFlush(any(Events.class))).thenAnswer(invocation -> {
                        Events event = invocation.getArgument(0);
                        event.setEventId(eventId);
                        return event;
                });

                mockMvc.perform(post("/v1/events")
                                .header("X-TenantId", "tenant-1")
                                .header("Idempotency-Key", "key-1")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {"event_type":"invoice.paid","payload":{"invoiceId":"inv-123","amount":42}}
                                                """))
                                .andExpect(status().isAccepted())
                                .andExpect(jsonPath("$.event_id").value(eventId.toString()))
                                .andExpect(jsonPath("$.status").value("Accepted"));

                verify(eventsRepository).saveAndFlush(any(Events.class));
                verify(outboxEventsRepository).saveAndFlush(any());
                verify(idempotencyKeysRepository).saveAndFlush(any(IdempotencyKeys.class));
        }

        @Test
        void ingestEvent_withReusedKeyReturnsPreviouslyAcceptedEventWithoutWritingAgain() throws Exception {
                UUID eventId = UUID.randomUUID();
                Events existingEvent = new Events();
                existingEvent.setEventId(eventId);
                existingEvent.setStatus("Accepted");
                IdempotencyKeys savedKey = new IdempotencyKeys();
                savedKey.setEventId(eventId);

                when(idempotencyKeysRepository.findById(any(IdempotencyKeyId.class))).thenReturn(Optional.of(savedKey));
                when(eventsRepository.findById(eventId)).thenReturn(Optional.of(existingEvent));

                mockMvc.perform(post("/v1/events")
                                .header("X-TenantId", "tenant-1")
                                .header("Idempotency-Key", "key-1")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {"event_type":"invoice.paid","payload":{"invoiceId":"inv-123","amount":42}}
                                                """))
                                .andExpect(status().isAccepted())
                                .andExpect(jsonPath("$.event_id").value(eventId.toString()))
                                .andExpect(jsonPath("$.status").value("Accepted"));

                verify(eventsRepository, never()).saveAndFlush(any(Events.class));
                verify(outboxEventsRepository, never()).saveAndFlush(any());
                verify(idempotencyKeysRepository, never()).saveAndFlush(any(IdempotencyKeys.class));
        }

        @Test
        void ingestEvent_withoutRequiredHeadersReturnsBadRequest() throws Exception {
                mockMvc.perform(post("/v1/events")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {"event_type":"invoice.paid","payload":{"invoiceId":"inv-123"}}
                                                """))
                                .andExpect(status().isBadRequest());
        }

        @Test
        void ingestEvent_withInvalidRequestBodyReturnsBadRequest() throws Exception {
                mockMvc.perform(post("/v1/events")
                                .header("X-TenantId", "tenant-1")
                                .header("Idempotency-Key", "key-1")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {"event_type":"","payload":{}}
                                                """))
                                .andExpect(status().isBadRequest());
        }
}
