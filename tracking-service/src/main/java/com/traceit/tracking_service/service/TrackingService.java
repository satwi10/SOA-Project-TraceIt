package com.traceit.tracking_service.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.traceit.tracking_service.client.NotificationClient;
import com.traceit.tracking_service.client.ShipmentClient;
import com.traceit.tracking_service.domain.Tracking;
import com.traceit.tracking_service.domain.TrackingHistory;
import com.traceit.tracking_service.dto.InitTrackingRequest;
import com.traceit.tracking_service.dto.LocationUpdateRequest;
import com.traceit.tracking_service.dto.NotificationTriggerRequest;
import com.traceit.tracking_service.dto.TrackingResponse;
import com.traceit.tracking_service.dto.VerifyOtpRequest;
import com.traceit.tracking_service.repository.TrackingHistoryRepository;
import com.traceit.tracking_service.repository.TrackingRepository;
import com.traceit.tracking_service.exception.ResourceNotFoundException;
import feign.FeignException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;

@Service
public class TrackingService {

    private static final Logger log = LoggerFactory.getLogger(TrackingService.class);

    private final TrackingRepository trackingRepository;
    private final TrackingHistoryRepository trackingHistoryRepository;
    private final NotificationClient notificationClient;
    private final ShipmentClient shipmentClient;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public TrackingService(
            TrackingRepository trackingRepository,
            TrackingHistoryRepository trackingHistoryRepository,
            NotificationClient notificationClient,
            ShipmentClient shipmentClient
    ) {
        this.trackingRepository = trackingRepository;
        this.trackingHistoryRepository = trackingHistoryRepository;
        this.notificationClient = notificationClient;
        this.shipmentClient = shipmentClient;
    }

    @Transactional
    public TrackingResponse initTracking(InitTrackingRequest request) {
        BigDecimal lat = request.getLatitude() != null ? request.getLatitude() : new BigDecimal("12.9716");
        BigDecimal lon = request.getLongitude() != null ? request.getLongitude() : new BigDecimal("77.5946");
        String initialCheckpoint = request.getInitialLocation() != null ? request.getInitialLocation() : "Booked";

        Tracking tracking = new Tracking(
                request.getShipmentId(),
                request.getTrackingNumber(),
                request.getCustomerId(),
                lat,
                lon,
                "BOOKED",
                initialCheckpoint
        );

        Tracking saved = trackingRepository.save(tracking);

        TrackingHistory initialHistory = new TrackingHistory(
                saved.getId(),
                lat,
                lon,
                "BOOKED",
                initialCheckpoint
        );
        trackingHistoryRepository.save(initialHistory);

        return new TrackingResponse(saved, List.of(initialHistory));
    }

    @Transactional
    public TrackingResponse updateLocationAndStatus(String trackingNumber, LocationUpdateRequest request) {
        Tracking tracking = trackingRepository.findByTrackingNumber(trackingNumber)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Tracking record not found for: " + trackingNumber));

        if ("DELIVERED".equalsIgnoreCase(tracking.getCurrentStatus())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Shipment " + trackingNumber + " is already DELIVERED and cannot receive further telemetry updates."
            );
        }

        if ("DELIVERED".equalsIgnoreCase(request.getStatus())) {
            String otp = request.getDeliveryOtp() != null ? request.getDeliveryOtp().trim() : "";
            if (otp.isEmpty()) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "4-digit delivery OTP is required when marking shipment as DELIVERED."
                );
            }
            try {
                shipmentClient.verifyDeliveryOtp(
                        trackingNumber,
                        new VerifyOtpRequest(otp, request.getPodNotes())
                );
            } catch (FeignException e) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        extractErrorMessage(e, "Delivery OTP verification failed for shipment " + trackingNumber)
                );
            }
        }

        if (request.getLatitude() != null) {
            tracking.setCurrentLatitude(request.getLatitude());
        }
        if (request.getLongitude() != null) {
            tracking.setCurrentLongitude(request.getLongitude());
        }
        if (request.getStatus() != null && !request.getStatus().isEmpty()) {
            tracking.setCurrentStatus(request.getStatus());
        }
        if (request.getCheckpointName() != null && !request.getCheckpointName().isEmpty()) {
            tracking.setCurrentCheckpoint(request.getCheckpointName());
        }

        Tracking saved = trackingRepository.save(tracking);

        TrackingHistory historyEntry = new TrackingHistory(
                saved.getId(),
                saved.getCurrentLatitude(),
                saved.getCurrentLongitude(),
                saved.getCurrentStatus(),
                saved.getCurrentCheckpoint()
        );
        trackingHistoryRepository.save(historyEntry);

        // Real notification call to NOTIFICATION-SERVICE via Feign
        triggerNotification(
                saved.getShipmentId(),
                saved.getCustomerId(),
                saved.getCurrentStatus(),
                saved.getCurrentCheckpoint(),
                "Your shipment " + saved.getTrackingNumber() + " is now " + saved.getCurrentStatus() + " at " + saved.getCurrentCheckpoint()
        );

        List<TrackingHistory> history = trackingHistoryRepository.findByTrackingIdOrderByRecordedAtAsc(saved.getId());
        return new TrackingResponse(saved, history);
    }

    public TrackingResponse getTrackingByNumber(String trackingNumber) {
        Tracking tracking = trackingRepository.findByTrackingNumber(trackingNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Tracking record not found for: " + trackingNumber));

        List<TrackingHistory> history = trackingHistoryRepository.findByTrackingIdOrderByRecordedAtAsc(tracking.getId());
        return new TrackingResponse(tracking, history);
    }

    public List<Tracking> getActiveShipments() {
        return trackingRepository.findByCurrentStatusNot("DELIVERED");
    }

    public void triggerNotification(Long shipmentId, Long customerId, String status, String checkpointName, String message) {
        if (customerId == null) {
            log.warn("Skipping notification for shipment {} because customerId is null", shipmentId);
            return;
        }
        try {
            NotificationTriggerRequest req = new NotificationTriggerRequest(
                    shipmentId,
                    customerId,
                    status,
                    checkpointName,
                    message,
                    "EMAIL"
            );
            notificationClient.sendNotification(req);
            log.info("Notification successfully sent via Feign to NOTIFICATION-SERVICE for shipment {}: {}", shipmentId, status);
        } catch (Exception e) {
            log.warn("Failed to send notification via Feign to NOTIFICATION-SERVICE: {}", e.getMessage());
        }
    }

    private String extractErrorMessage(FeignException e, String fallback) {
        try {
            String body = e.contentUTF8();
            if (body != null && !body.isBlank()) {
                JsonNode node = objectMapper.readTree(body);
                if (node.has("message") && !node.get("message").asText().isBlank()) {
                    return node.get("message").asText();
                }
            }
        } catch (Exception ignored) {}
        return fallback;
    }
}
