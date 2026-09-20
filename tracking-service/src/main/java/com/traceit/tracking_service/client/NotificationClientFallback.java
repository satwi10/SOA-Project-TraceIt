package com.traceit.tracking_service.client;

import com.traceit.tracking_service.dto.NotificationTriggerRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;

@Component
public class NotificationClientFallback implements NotificationClient {

    private static final Logger log = LoggerFactory.getLogger(NotificationClientFallback.class);

    @Override
    public ResponseEntity<?> sendNotification(NotificationTriggerRequest request) {
        log.warn("Resilience4j Circuit Breaker Fallback triggered: notification-service is unreachable. Tracking update committed, missed notification logged for shipmentId: {}, customerId: {}, status: {}",
                request != null ? request.getShipmentId() : "UNKNOWN",
                request != null ? request.getCustomerId() : "UNKNOWN",
                request != null ? request.getStatus() : "UNKNOWN");
        return ResponseEntity.ok().build();
    }
}
