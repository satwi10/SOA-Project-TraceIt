package com.traceit.api_gateway.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ServerWebExchange;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/fallback")
public class FallbackController {

    private Map<String, Object> createFallbackBody(String serviceName, String defaultPath, ServerWebExchange exchange) {
        String path = exchange != null && exchange.getRequest() != null ? exchange.getRequest().getURI().getPath() : defaultPath;
        String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss"));
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("timestamp", timestamp);
        body.put("status", HttpStatus.SERVICE_UNAVAILABLE.value());
        body.put("error", "Service Unavailable");
        body.put("message", serviceName + " is temporarily unavailable or timed out. Please retry shortly.");
        body.put("path", path);
        return body;
    }

    @RequestMapping("/shipments")
    public ResponseEntity<Map<String, Object>> shipmentFallback(ServerWebExchange exchange) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(createFallbackBody("Shipment Service", "/api/shipments", exchange));
    }

    @RequestMapping("/tracking")
    public ResponseEntity<Map<String, Object>> trackingFallback(ServerWebExchange exchange) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(createFallbackBody("Tracking Service", "/api/tracking", exchange));
    }

    @RequestMapping("/notifications")
    public ResponseEntity<Map<String, Object>> notificationFallback(ServerWebExchange exchange) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(createFallbackBody("Notification Service", "/api/notifications", exchange));
    }

    @RequestMapping("/auth")
    public ResponseEntity<Map<String, Object>> authFallback(ServerWebExchange exchange) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(createFallbackBody("Authentication Service", "/api/auth", exchange));
    }
}
