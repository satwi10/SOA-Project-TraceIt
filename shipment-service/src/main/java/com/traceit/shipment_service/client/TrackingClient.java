package com.traceit.shipment_service.client;

import com.traceit.shipment_service.dto.InitTrackingRequest;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(name = "TRACKING-SERVICE", fallback = TrackingClientFallback.class)
public interface TrackingClient {

    @PostMapping("/api/tracking/init")
    ResponseEntity<?> initTracking(@RequestBody InitTrackingRequest request);
}
