package com.traceit.api_gateway.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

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

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(503, response.getBody().get("status"));
        assertEquals("Service Unavailable", response.getBody().get("error"));
        assertTrue(response.getBody().get("message").toString().contains("Shipment Service is temporarily unavailable"));
        assertEquals("/api/shipments", response.getBody().get("path"));
    }

    @Test
    void testTrackingFallbackReturns503() {
        MockServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/api/tracking/SWIFT-1").build());
        ResponseEntity<Map<String, Object>> response = fallbackController.trackingFallback(exchange);

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(503, response.getBody().get("status"));
        assertEquals("Service Unavailable", response.getBody().get("error"));
        assertTrue(response.getBody().get("message").toString().contains("Tracking Service is temporarily unavailable"));
        assertEquals("/api/tracking/SWIFT-1", response.getBody().get("path"));
    }

    @Test
    void testNotificationFallbackReturns503() {
        MockServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/api/notifications").build());
        ResponseEntity<Map<String, Object>> response = fallbackController.notificationFallback(exchange);

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(503, response.getBody().get("status"));
        assertEquals("Service Unavailable", response.getBody().get("error"));
        assertTrue(response.getBody().get("message").toString().contains("Notification Service is temporarily unavailable"));
        assertEquals("/api/notifications", response.getBody().get("path"));
    }

    @Test
    void testAuthFallbackReturns503() {
        MockServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/api/auth/login").build());
        ResponseEntity<Map<String, Object>> response = fallbackController.authFallback(exchange);

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(503, response.getBody().get("status"));
        assertEquals("Service Unavailable", response.getBody().get("error"));
        assertTrue(response.getBody().get("message").toString().contains("Authentication Service is temporarily unavailable"));
        assertEquals("/api/auth/login", response.getBody().get("path"));
    }
}
