package com.traceit.tracking_service.controller;

import com.traceit.tracking_service.dto.InitTrackingRequest;
import com.traceit.tracking_service.dto.LocationUpdateRequest;
import com.traceit.tracking_service.dto.TrackingResponse;
import com.traceit.tracking_service.service.TrackingService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/tracking")
public class TrackingController {

    private final TrackingService trackingService;

    public TrackingController(TrackingService trackingService) {
        this.trackingService = trackingService;
    }

    @PostMapping("/init")
    public ResponseEntity<TrackingResponse> initTracking(@RequestBody InitTrackingRequest request) {
        TrackingResponse response = trackingService.initTracking(request);
        return new ResponseEntity<>(response, HttpStatus.CREATED);
    }

    @PatchMapping("/{trackingNumber}/update")
    public ResponseEntity<TrackingResponse> updateTracking(
            @PathVariable String trackingNumber,
            @RequestBody LocationUpdateRequest request,
            @RequestHeader(value = "X-Role", required = false) String role
    ) {
        if (role == null || (!role.equalsIgnoreCase("ROLE_COURIER") && !role.equalsIgnoreCase("COURIER") 
                && !role.equalsIgnoreCase("ROLE_ADMIN") && !role.equalsIgnoreCase("ADMIN"))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied: COURIER role required");
        }
        return ResponseEntity.ok(trackingService.updateLocationAndStatus(trackingNumber, request));
    }

    @GetMapping("/{trackingNumber}")
    public ResponseEntity<TrackingResponse> getTracking(@PathVariable String trackingNumber) {
        return ResponseEntity.ok(trackingService.getTrackingByNumber(trackingNumber));
    }
}
