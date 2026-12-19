package com.varish.webhooks;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import com.varish.webhooks.delivery.Signatures;

/**
 * The whole path with real Postgres and Kafka: API -> outbox -> Kafka -> fan-out -> HTTP,
 * against a receiver that fails the first request and accepts the retry.
 * Kafka runs in-process (EmbeddedKafka); Testcontainers' Kafka module doesn't start on Docker 29 yet.
 */
@EmbeddedKafka(partitions = 3, topics = "webhook-events")
@SpringBootTest(properties = {
        "spring.kafka.bootstrap-servers=${spring.embedded.kafka.brokers}",
        "webhooks.retry-delays=1s,1s,1s",
        "webhooks.demo-receiver=false"})
@AutoConfigureMockMvc
@Testcontainers
class WebhookFlowTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");


    record Received(String id, String timestamp, String signature, String body) {
    }

    static HttpServer receiver;
    static final AtomicInteger calls = new AtomicInteger();
    static final List<Received> received = new CopyOnWriteArrayList<>();

    @BeforeAll
    static void startReceiver() throws IOException {
        receiver = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        receiver.createContext("/hook", exchange -> {
            String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            var headers = exchange.getRequestHeaders();
            received.add(new Received(headers.getFirst("Webhook-Id"), headers.getFirst("Webhook-Timestamp"),
                    headers.getFirst("Webhook-Signature"), body));
            int status = calls.incrementAndGet() == 1 ? 500 : 200;
            exchange.sendResponseHeaders(status, -1);
            exchange.close();
        });
        receiver.start();
    }

    @AfterAll
    static void stopReceiver() {
        receiver.stop(0);
    }

    @Autowired
    MockMvc mvc;

    @Autowired
    ObjectMapper mapper;

    @Test
    void retriesAFailedDeliveryAndSendsTheEventOnlyOnce() throws Exception {
        String url = "http://localhost:" + receiver.getAddress().getPort() + "/hook";
        JsonNode endpoint = json(mvc.perform(post("/api/endpoints")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"url\":\"" + url + "\",\"eventTypes\":\"order.created\"}"))
                .andExpect(status().isCreated()));

        String event = "{\"type\":\"order.created\",\"data\":{\"orderId\":42}}";
        JsonNode first = json(mvc.perform(post("/api/events").header("Idempotency-Key", "order-42")
                        .contentType(MediaType.APPLICATION_JSON).content(event))
                .andExpect(status().isAccepted()));
        JsonNode again = json(mvc.perform(post("/api/events").header("Idempotency-Key", "order-42")
                        .contentType(MediaType.APPLICATION_JSON).content(event))
                .andExpect(status().isOk()));
        assertThat(again.get("id")).isEqualTo(first.get("id"));
        assertThat(again.get("duplicate").asBoolean()).isTrue();

        String endpointId = endpoint.get("id").asText();
        await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> {
            JsonNode page = json(mvc.perform(get("/api/deliveries").param("endpointId", endpointId)));
            assertThat(page.get("total").asInt()).isEqualTo(1);
            JsonNode delivery = page.get("items").get(0);
            assertThat(delivery.get("status").asText()).isEqualTo("SUCCEEDED");
            assertThat(delivery.get("attemptCount").asInt()).isEqualTo(2);
        });

        // Both attempts carried the same event id and a signature the receiver can check.
        assertThat(received).hasSize(2);
        String secret = endpoint.get("secret").asText();
        for (Received r : received) {
            assertThat(r.id()).isEqualTo(first.get("id").asText());
            assertThat(Signatures.verify(secret, r.id(), Long.parseLong(r.timestamp()), r.body(), r.signature())).isTrue();
        }
        assertThat(mapper.readTree(received.get(0).body()).at("/data/orderId").asInt()).isEqualTo(42);
    }

    private JsonNode json(org.springframework.test.web.servlet.ResultActions result) throws Exception {
        return mapper.readTree(result.andReturn().getResponse().getContentAsString());
    }
}
