package com.webhookengine.controlplane;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import com.webhookengine.controlplane.repository.EventsRepository;
import com.webhookengine.controlplane.repository.IdempotencyKeysRepository;
import com.webhookengine.controlplane.repository.OutboxEventsRepository;

@Testcontainers
@SpringBootTest
@AutoConfigureMockMvc
class EventsIngestionIntegrationTest {

    @Container
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16-alpine");

    @DynamicPropertySource
    static void postgresProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.flyway.enabled", () -> "true");
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private EventsRepository eventsRepository;

    @Autowired
    private OutboxEventsRepository outboxEventsRepository;

    @Autowired
    private IdempotencyKeysRepository idempotencyKeysRepository;

    @Autowired
    private Flyway flyway;

    @BeforeEach
    void clearIngestedData() {
        idempotencyKeysRepository.deleteAll();
        outboxEventsRepository.deleteAll();
        eventsRepository.deleteAll();
    }

    @Test
    void migrationsAndRepositoriesAreAvailable() {
        assertThat(flyway.info().all())
                .extracting(info -> info.getVersion().toString())
                .containsExactly("1", "2", "3", "4");

        assertThat(eventsRepository.count()).isZero();
        assertThat(outboxEventsRepository.count()).isZero();
        assertThat(idempotencyKeysRepository.count()).isZero();
    }

    @Test
    void ingestInitialEventThenReplayReturnsSameEventAndDoesNotDuplicateRows() throws Exception {
        String requestBody = """
                {"event_type":"invoice.paid","payload":{"invoiceId":"inv-123","amount":42}}
                """;

        MvcResult initial = mockMvc.perform(post("/v1/events")
                .header("X-TenantId", "tenant-1")
                .header("Idempotency-Key", "key-1")
                .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                .content(requestBody))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.event_id").isNotEmpty())
                .andExpect(jsonPath("$.status").value("accepted"))
                .andReturn();

        JsonNode initialResponse = new ObjectMapper().readTree(initial.getResponse().getContentAsString());
        String eventId = initialResponse.get("event_id").asText();

        assertThat(eventsRepository.count()).isEqualTo(1);
        assertThat(outboxEventsRepository.count()).isEqualTo(1);
        assertThat(idempotencyKeysRepository.count()).isEqualTo(1);

        mockMvc.perform(post("/v1/events")
                .header("X-TenantId", "tenant-1")
                .header("Idempotency-Key", "key-1")
                .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                .content(requestBody))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.event_id").value(eventId))
                .andExpect(jsonPath("$.status").value("accepted"));

        assertThat(eventsRepository.count()).isEqualTo(1);
        assertThat(outboxEventsRepository.count()).isEqualTo(1);
        assertThat(idempotencyKeysRepository.count()).isEqualTo(1);
    }

    @Test
    void concurrentIngestWithSameTenantAndKeyReturnsOneEventAndNoDuplicates() throws Exception {
        String requestBody = """
                {"event_type":"invoice.paid","payload":{"invoiceId":"inv-concurrent","amount":42}}
                """;

        ExecutorService executor = Executors.newFixedThreadPool(4);
        try {
            List<Callable<MvcResult>> requests = new ArrayList<>();
            for (int i = 0; i < 4; i++) {
                requests.add(() -> mockMvc.perform(post("/v1/events")
                        .header("X-TenantId", "tenant-concurrent")
                        .header("Idempotency-Key", "key-concurrent")
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content(requestBody))
                        .andExpect(status().isAccepted())
                        .andExpect(jsonPath("$.event_id").isNotEmpty())
                        .andExpect(jsonPath("$.status").value("accepted"))
                        .andReturn());
            }

            List<Future<MvcResult>> responses = executor.invokeAll(requests)
                    .stream()
                    .toList();

            JsonNode firstResponse = new ObjectMapper()
                    .readTree(responses.get(0).get().getResponse().getContentAsString());
            String eventId = firstResponse.get("event_id").asText();

            for (Future<MvcResult> response : responses) {
                JsonNode responseBody = new ObjectMapper()
                        .readTree(response.get().getResponse().getContentAsString());
                assertThat(responseBody.get("event_id").asText()).isEqualTo(eventId);
            }
        } finally {
            executor.shutdownNow();
        }

        assertThat(eventsRepository.count()).isEqualTo(1);
        assertThat(outboxEventsRepository.count()).isEqualTo(1);
        assertThat(idempotencyKeysRepository.count()).isEqualTo(1);
    }
}
