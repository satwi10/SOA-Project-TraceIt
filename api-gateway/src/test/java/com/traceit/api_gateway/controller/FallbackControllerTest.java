package com.traceit.api_gateway.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

public class FallbackControllerTest {

    private FallbackController fallbackController;

    @BeforeEach
    void setUp() {
        fallbackController = new FallbackController();
    }

    @Test
    void testShipmentFallbackReturns503() {
        MockServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/api/shipments").build());
        ResponseEntity<Map<String, Object>> response = fallbackController.shipmentFallback(exchange);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().get("status")).isEqualTo(503);
        assertThat(response.getBody().get("error")).isEqualTo("Service Unavailable");
        assertThat(response.getBody().get("message").toString()).contains("Shipment Service is temporarily unavailable");
        assertThat(response.getBody().get("path")).isEqualTo("/api/shipments");
    }

    @Test
    void testTrackingFallbackReturns503() {
        MockServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/api/tracking/SWIFT-1").build());
        ResponseEntity<Map<String, Object>> response = fallbackController.trackingFallback(exchange);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().get("status")).isEqualTo(503);
        assertThat(response.getBody().get("error")).isEqualTo("Service Unavailable");
        assertThat(response.getBody().get("message").toString()).contains("Tracking Service is temporarily unavailable");
        assertThat(response.getBody().get("path")).isEqualTo("/api/tracking/SWIFT-1");
    }

    @Test
    void testNotificationFallbackReturns503() {
        MockServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/api/notifications").build());
        ResponseEntity<Map<String, Object>> response = fallbackController.notificationFallback(exchange);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().get("status")).isEqualTo(503);
        assertThat(response.getBody().get("error")).isEqualTo("Service Unavailable");
        assertThat(response.getBody().get("message").toString()).contains("Notification Service is temporarily unavailable");
        assertThat(response.getBody().get("path")).isEqualTo("/api/notifications");
    }

    @Test
    void testAuthFallbackReturns503() {
        MockServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/api/auth/login").build());
        ResponseEntity<Map<String, Object>> response = fallbackController.authFallback(exchange);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().get("status")).isEqualTo(503);
        assertThat(response.getBody().get("error")).isEqualTo("Service Unavailable");
        assertThat(response.getBody().get("message").toString()).contains("Authentication Service is temporarily unavailable");
        assertThat(response.getBody().get("path")).isEqualTo("/api/auth/login");
    }
}
