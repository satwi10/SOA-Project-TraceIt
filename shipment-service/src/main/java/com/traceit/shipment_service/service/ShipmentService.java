package com.traceit.shipment_service.service;

import com.traceit.shipment_service.client.TrackingClient;
import com.traceit.shipment_service.domain.Shipment;
import com.traceit.shipment_service.dto.BookingRequest;
import com.traceit.shipment_service.dto.InitTrackingRequest;
import com.traceit.shipment_service.dto.ShipmentResponse;
import com.traceit.shipment_service.dto.VerifyOtpRequest;
import com.traceit.shipment_service.exception.BadRequestException;
import com.traceit.shipment_service.repository.ShipmentRepository;
import com.traceit.shipment_service.exception.ResourceNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class ShipmentService {

    private static final Logger log = LoggerFactory.getLogger(ShipmentService.class);
    private static final SecureRandom OTP_RANDOM = new SecureRandom();

    private final ShipmentRepository shipmentRepository;
    private final TrackingClient trackingClient;

    public ShipmentService(ShipmentRepository shipmentRepository, TrackingClient trackingClient) {
        this.shipmentRepository = shipmentRepository;
        this.trackingClient = trackingClient;
    }

    public ShipmentResponse bookShipment(BookingRequest request, Long authenticatedUserId) {
        if (authenticatedUserId == null) {
            throw new IllegalArgumentException("Authenticated Customer ID is required");
        }
        Long customerId = authenticatedUserId;

        String trackingNumber = "SWIFT-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

        Shipment shipment = new Shipment(
                trackingNumber,
                customerId,
                request.getPickupAddress(),
                request.getDeliveryAddress(),
                request.getPackageDetails(),
                "BOOKED"
        );
        shipment.setDeliveryOtp(String.format("%04d", OTP_RANDOM.nextInt(10000)));

        Shipment savedShipment = shipmentRepository.save(shipment);

        // Notify Tracking Service via Feign
        try {
            InitTrackingRequest initReq = new InitTrackingRequest(
                    savedShipment.getId(),
                    savedShipment.getTrackingNumber(),
                    savedShipment.getCustomerId(),
                    savedShipment.getPickupAddress()
            );
            trackingClient.initTracking(initReq);
            log.info("Initialized tracking record for shipment: {}", trackingNumber);
        } catch (Exception e) {
            log.warn("Failed to contact tracking-service for tracking initialization: {}", e.getMessage());
        }

        return new ShipmentResponse(savedShipment);
    }

    public ShipmentResponse getShipmentByTrackingNumber(String trackingNumber) {
        return getShipmentByTrackingNumber(trackingNumber, false);
    }

    public ShipmentResponse getShipmentByTrackingNumber(String trackingNumber, boolean includeOtp) {
        Shipment shipment = shipmentRepository.findByTrackingNumber(trackingNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Shipment not found with tracking number: " + trackingNumber));
        return new ShipmentResponse(shipment, includeOtp);
    }

    public List<ShipmentResponse> getShipmentsByCustomerId(Long customerId) {
        return shipmentRepository.findByCustomerId(customerId)
                .stream()
                .map(s -> new ShipmentResponse(s, true))
                .collect(Collectors.toList());
    }

    public List<ShipmentResponse> getAllShipments() {
        return shipmentRepository.findAll()
                .stream()
                .map(s -> new ShipmentResponse(s, false))
                .collect(Collectors.toList());
    }

    public ShipmentResponse updateStatus(String trackingNumber, String newStatus) {
        Shipment shipment = shipmentRepository.findByTrackingNumber(trackingNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Shipment not found: " + trackingNumber));
        shipment.setStatus(newStatus);
        return new ShipmentResponse(shipmentRepository.save(shipment), false);
    }

    public ShipmentResponse verifyOtpAndMarkDelivered(String trackingNumber, VerifyOtpRequest request) {
        Shipment shipment = shipmentRepository.findByTrackingNumber(trackingNumber)
                .orElseThrow(() -> new BadRequestException("Shipment not found with tracking number: " + trackingNumber));

        if ("DELIVERED".equalsIgnoreCase(shipment.getStatus())) {
            throw new BadRequestException("Shipment " + trackingNumber + " is already marked as DELIVERED.");
        }

        String providedOtp = request != null && request.getOtp() != null ? request.getOtp().trim() : "";
        if (providedOtp.isEmpty() || shipment.getDeliveryOtp() == null || !shipment.getDeliveryOtp().equals(providedOtp)) {
            throw new BadRequestException("Invalid 4-digit delivery OTP for shipment " + trackingNumber + ".");
        }

        shipment.setStatus("DELIVERED");
        shipment.setPodNotes(request.getPodNotes() != null && !request.getPodNotes().trim().isEmpty()
                ? request.getPodNotes().trim() : null);
        shipment.setDeliveredAt(LocalDateTime.now());

        Shipment saved = shipmentRepository.save(shipment);
        log.info("Verified delivery OTP and marked shipment {} as DELIVERED", trackingNumber);
        return new ShipmentResponse(saved, false);
    }
}
