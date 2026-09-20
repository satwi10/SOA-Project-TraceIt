package com.traceit.shipment_service.controller;

import com.traceit.shipment_service.dto.BookingRequest;
import com.traceit.shipment_service.dto.ShipmentResponse;
import com.traceit.shipment_service.service.ShipmentService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/shipments")
public class ShipmentController {

    private final ShipmentService shipmentService;

    public ShipmentController(ShipmentService shipmentService) {
        this.shipmentService = shipmentService;
    }

    @PostMapping
    public ResponseEntity<?> bookShipment(
            @RequestBody BookingRequest request,
            @RequestHeader(value = "X-User-Id", required = false) String userIdHeader
    ) {
        if (userIdHeader == null || userIdHeader.trim().isEmpty()) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("Missing required X-User-Id header");
        }
        try {
            Long userId = Long.parseLong(userIdHeader.trim());
            ShipmentResponse response = shipmentService.bookShipment(request, userId);
            return new ResponseEntity<>(response, HttpStatus.CREATED);
        } catch (NumberFormatException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("Invalid X-User-Id format");
        }
    }

    @GetMapping("/{trackingNumber}")
    public ResponseEntity<ShipmentResponse> getShipment(@PathVariable String trackingNumber) {
        return ResponseEntity.ok(shipmentService.getShipmentByTrackingNumber(trackingNumber));
    }

    @GetMapping("/customer/{customerId}")
    public ResponseEntity<List<ShipmentResponse>> getCustomerShipments(@PathVariable Long customerId) {
        return ResponseEntity.ok(shipmentService.getShipmentsByCustomerId(customerId));
    }

    @GetMapping
    public ResponseEntity<List<ShipmentResponse>> getAllShipments() {
        return ResponseEntity.ok(shipmentService.getAllShipments());
    }

    @GetMapping("/my-shipments")
    public ResponseEntity<List<ShipmentResponse>> getMyShipments(
            @RequestHeader(value = "X-User-Id", required = true) String userIdHeader
    ) {
        Long userId = Long.parseLong(userIdHeader);
        return ResponseEntity.ok(shipmentService.getShipmentsByCustomerId(userId));
    }
}
