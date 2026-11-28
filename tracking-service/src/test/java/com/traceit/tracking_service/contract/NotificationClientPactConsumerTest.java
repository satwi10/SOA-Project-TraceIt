package com.traceit.tracking_service.contract;

import au.com.dius.pact.consumer.MockServer;
import au.com.dius.pact.consumer.dsl.LambdaDsl;
import au.com.dius.pact.consumer.dsl.PactDslWithProvider;
import au.com.dius.pact.consumer.junit5.PactConsumerTestExt;
import au.com.dius.pact.consumer.junit5.PactTestFor;
import au.com.dius.pact.core.model.V4Pact;
import au.com.dius.pact.core.model.annotations.Pact;
import com.traceit.tracking_service.client.NotificationClient;
import com.traceit.tracking_service.dto.NotificationTriggerRequest;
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
        "spring.cloud.openfeign.client.config.NOTIFICATION-SERVICE.url=http://localhost:18084",
        "spring.cloud.circuitbreaker.resilience4j.enabled=false",
        "spring.cloud.openfeign.circuitbreaker.enabled=false"
})
@ExtendWith(PactConsumerTestExt.class)
@PactTestFor(providerName = "notification-service", port = "18084")
public class NotificationClientPactConsumerTest {

    private static final String GATEWAY_SECRET = "traceit-internal-gateway-secret-2026";

    @Autowired
    private NotificationClient notificationClient;

    @Pact(consumer = "tracking-service")
    public V4Pact sendNotificationSuccessPact(PactDslWithProvider builder) {
        return builder
                .given("notification-service is ready to send notifications")
                .uponReceiving("a valid notification trigger request")
                .path("/api/notifications")
                .method("POST")
                .headers(Map.of(
                        "Content-Type", "application/json",
                        "X-Gateway-Secret", GATEWAY_SECRET
                ))
                .body(LambdaDsl.newJsonBody(body -> {
                    body.integerType("shipmentId", 101);
                    body.integerType("customerId", 10);
                    body.stringType("status", "IN_TRANSIT");
                    body.stringType("checkpointName", "Regional Hub");
                    body.stringType("message", "Your shipment is in transit");
                    body.stringType("channel", "EMAIL");
                }).build())
                .willRespondWith()
                .status(201)
                .headers(Map.of("Content-Type", "application/json"))
                .body(LambdaDsl.newJsonBody(body -> {
                    body.integerType("id", 1);
                    body.integerType("shipmentId", 101);
                    body.integerType("customerId", 10);
                    body.stringType("message", "Your shipment is in transit");
                    body.stringValue("channel", "EMAIL");
                    body.stringValue("status", "SENT");
                }).build())
                .toPact(V4Pact.class);
    }

    @Pact(consumer = "tracking-service")
    public V4Pact sendNotificationInvalidBodyPact(PactDslWithProvider builder) {
        return builder
                .given("notification-service validates notification requests")
                .uponReceiving("an invalid notification request with null shipmentId and invalid channel")
                .path("/api/notifications")
                .method("POST")
                .headers(Map.of(
                        "Content-Type", "application/json",
                        "X-Gateway-Secret", GATEWAY_SECRET
                ))
                .body(LambdaDsl.newJsonBody(body -> {
                    body.nullValue("shipmentId");
                    body.nullValue("customerId");
                    body.stringValue("status", "");
                    body.nullValue("checkpointName");
                    body.nullValue("message");
                    body.stringValue("channel", "INVALID_CHANNEL");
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
    @PactTestFor(pactMethod = "sendNotificationSuccessPact")
    void sendNotification_ValidRequest_Returns201(MockServer mockServer) {
        NotificationTriggerRequest request = new NotificationTriggerRequest(
                101L, 10L, "IN_TRANSIT", "Regional Hub", "Your shipment is in transit", "EMAIL"
        );

        ResponseEntity<?> response = notificationClient.sendNotification(request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(response.getBody()).isNotNull();
    }

    @Test
    @PactTestFor(pactMethod = "sendNotificationInvalidBodyPact")
    void sendNotification_InvalidRequest_ThrowsBadRequest400(MockServer mockServer) {
        NotificationTriggerRequest invalidRequest = new NotificationTriggerRequest(
                null, null, "", null, null, "INVALID_CHANNEL"
        );

        assertThatThrownBy(() -> notificationClient.sendNotification(invalidRequest))
                .isInstanceOf(FeignException.BadRequest.class);
    }
}
