package com.traceit.shipment_service.controller;

import com.traceit.shipment_service.dto.BookingRequest;
import com.traceit.shipment_service.dto.ShipmentResponse;
import com.traceit.shipment_service.dto.VerifyOtpRequest;
import com.traceit.shipment_service.service.ShipmentService;
import com.traceit.shipment_service.exception.BadRequestException;
import com.traceit.shipment_service.exception.ForbiddenException;
import jakarta.validation.Valid;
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
    public ResponseEntity<ShipmentResponse> bookShipment(
            @Valid @RequestBody BookingRequest request,
            @RequestHeader(value = "X-User-Id", required = false) String userIdHeader
    ) {
        if (userIdHeader == null || userIdHeader.trim().isEmpty()) {
            throw new BadRequestException("Missing required X-User-Id header");
        }
        try {
            Long userId = Long.parseLong(userIdHeader.trim());
            ShipmentResponse response = shipmentService.bookShipment(request, userId);
            return new ResponseEntity<>(response, HttpStatus.CREATED);
        } catch (NumberFormatException e) {
            throw new BadRequestException("Invalid X-User-Id format");
        }
    }

    @GetMapping("/{trackingNumber}")
    public ResponseEntity<ShipmentResponse> getShipment(
            @PathVariable String trackingNumber,
            @RequestHeader(value = "X-User-Id", required = false) String userIdHeader,
            @RequestHeader(value = "X-Role", required = false) String roleHeader
    ) {
        ShipmentResponse shipment = shipmentService.getShipmentByTrackingNumber(trackingNumber, true);
        boolean isOwner = false;
        if (userIdHeader != null && !userIdHeader.trim().isEmpty()) {
            try {
                Long authUserId = Long.parseLong(userIdHeader.trim());
                isOwner = authUserId.equals(shipment.getCustomerId());
                boolean isPrivileged = roleHeader != null && (
                        roleHeader.equalsIgnoreCase("ADMIN") || roleHeader.equalsIgnoreCase("ROLE_ADMIN")
                        || roleHeader.equalsIgnoreCase("COURIER") || roleHeader.equalsIgnoreCase("ROLE_COURIER"));
                if (!isPrivileged && !isOwner) {
                    throw new ForbiddenException("Access denied: You cannot view another customer's shipment data.");
                }
            } catch (NumberFormatException ignored) {}
        }
        if (!isOwner) {
            shipment.setDeliveryOtp(null);
        }
        return ResponseEntity.ok(shipment);
    }

    @PostMapping("/internal/{trackingNumber}/verify-otp")
    public ResponseEntity<ShipmentResponse> verifyDeliveryOtp(
            @PathVariable String trackingNumber,
            @Valid @RequestBody VerifyOtpRequest request
    ) {
        return ResponseEntity.ok(shipmentService.verifyOtpAndMarkDelivered(trackingNumber, request));
    }

    @GetMapping("/customer/{customerId}")
    public ResponseEntity<List<ShipmentResponse>> getCustomerShipments(
            @PathVariable Long customerId,
            @RequestHeader(value = "X-User-Id", required = false) String userIdHeader,
            @RequestHeader(value = "X-Role", required = false) String roleHeader
    ) {
        if (userIdHeader != null && !userIdHeader.trim().isEmpty()) {
            try {
                Long authUserId = Long.parseLong(userIdHeader.trim());
                boolean isPrivileged = roleHeader != null && (
                        roleHeader.equalsIgnoreCase("ADMIN") || roleHeader.equalsIgnoreCase("ROLE_ADMIN")
                        || roleHeader.equalsIgnoreCase("COURIER") || roleHeader.equalsIgnoreCase("ROLE_COURIER"));
                if (!isPrivileged && !authUserId.equals(customerId)) {
                    throw new ForbiddenException("Access denied: You cannot view another customer's shipments.");
                }
            } catch (NumberFormatException ignored) {}
        }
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
