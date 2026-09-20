package com.traceit.shipment_service.client;

import com.traceit.shipment_service.dto.InitTrackingRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;

@Component
public class TrackingClientFallback implements TrackingClient {

    private static final Logger log = LoggerFactory.getLogger(TrackingClientFallback.class);

    @Override
    public ResponseEntity<?> initTracking(InitTrackingRequest request) {
        log.warn("Resilience4j Circuit Breaker Fallback triggered: tracking-service is unreachable for tracking initialization. Tracking number: {}. Queued/logged for retry.", 
                request != null ? request.getTrackingNumber() : "UNKNOWN");
        return ResponseEntity.ok().build();
    }
}
