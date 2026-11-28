package com.traceit.shipment_service.contract;

import au.com.dius.pact.consumer.MockServer;
import au.com.dius.pact.consumer.dsl.LambdaDsl;
import au.com.dius.pact.consumer.dsl.PactDslWithProvider;
import au.com.dius.pact.consumer.junit5.PactConsumerTestExt;
import au.com.dius.pact.consumer.junit5.PactTestFor;
import au.com.dius.pact.core.model.V4Pact;
import au.com.dius.pact.core.model.annotations.Pact;
import com.traceit.shipment_service.client.TrackingClient;
import com.traceit.shipment_service.dto.InitTrackingRequest;
import feign.FeignException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(properties = {
        "spring.cloud.openfeign.client.config.TRACKING-SERVICE.url=http://localhost:18083",
        "spring.cloud.circuitbreaker.resilience4j.enabled=false",
        "spring.cloud.openfeign.circuitbreaker.enabled=false"
})
@ExtendWith(PactConsumerTestExt.class)
@PactTestFor(providerName = "tracking-service", port = "18083")
public class TrackingClientPactConsumerTest {

    private static final String GATEWAY_SECRET = "traceit-internal-gateway-secret-2026";

    @Autowired
    private TrackingClient trackingClient;

    @Pact(consumer = "shipment-service")
    public V4Pact initTrackingSuccessPact(PactDslWithProvider builder) {
        return builder
                .given("tracking-service is ready to initialize tracking")
                .uponReceiving("a valid tracking initialization request")
                .path("/api/tracking/init")
                .method("POST")
                .headers(Map.of(
                        "Content-Type", "application/json",
                        "X-Gateway-Secret", GATEWAY_SECRET
                ))
                .body(LambdaDsl.newJsonBody(body -> {
                    body.integerType("shipmentId", 101);
                    body.stringType("trackingNumber", "SWIFT-PACT-001");
                    body.integerType("customerId", 10);
                    body.stringType("initialLocation", "Bengaluru Hub");
                }).build())
                .willRespondWith()
                .status(201)
                .headers(Map.of("Content-Type", "application/json"))
                .body(LambdaDsl.newJsonBody(body -> {
                    body.integerType("id", 1);
                    body.integerType("shipmentId", 101);
                    body.stringType("trackingNumber", "SWIFT-PACT-001");
                    body.integerType("customerId", 10);
                    body.stringValue("currentStatus", "BOOKED");
                    body.stringType("currentCheckpoint", "Bengaluru Hub");
                }).build())
                .toPact(V4Pact.class);
    }

    @Pact(consumer = "shipment-service")
    public V4Pact initTrackingInvalidBodyPact(PactDslWithProvider builder) {
        return builder
                .given("tracking-service validates init tracking requests")
                .uponReceiving("an invalid tracking initialization request with missing shipmentId and blank trackingNumber")
                .path("/api/tracking/init")
                .method("POST")
                .headers(Map.of(
                        "Content-Type", "application/json",
                        "X-Gateway-Secret", GATEWAY_SECRET
                ))
                .body(LambdaDsl.newJsonBody(body -> {
                    body.nullValue("shipmentId");
                    body.stringValue("trackingNumber", "");
                    body.integerType("customerId", 10);
                    body.stringType("initialLocation", "Bengaluru Hub");
                }).build())
                .willRespondWith()
                .status(400)
                .headers(Map.of("Content-Type", "application/json"))
                .body(LambdaDsl.newJsonBody(body -> {
                    body.numberValue("status", 400);
                    body.stringValue("error", "Bad Request");
                }).build())
                .toPact(V4Pact.class);
    }

    @Test
    @PactTestFor(pactMethod = "initTrackingSuccessPact")
    void initTracking_ValidRequest_Returns201(MockServer mockServer) {
        InitTrackingRequest request = new InitTrackingRequest(101L, "SWIFT-PACT-001", 10L, "Bengaluru Hub");

        ResponseEntity<?> response = trackingClient.initTracking(request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(response.getBody()).isNotNull();
    }

    @Test
    @PactTestFor(pactMethod = "initTrackingInvalidBodyPact")
    void initTracking_InvalidRequest_ThrowsBadRequest400(MockServer mockServer) {
        InitTrackingRequest invalidRequest = new InitTrackingRequest(null, "", 10L, "Bengaluru Hub");

        assertThatThrownBy(() -> trackingClient.initTracking(invalidRequest))
                .isInstanceOf(FeignException.BadRequest.class);
    }
}
