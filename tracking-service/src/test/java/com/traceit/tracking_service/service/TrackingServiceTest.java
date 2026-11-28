package com.traceit.tracking_service.service;

import com.traceit.tracking_service.client.NotificationClient;
import com.traceit.tracking_service.client.ShipmentClient;
import com.traceit.tracking_service.controller.TrackingController;
import com.traceit.tracking_service.domain.Tracking;
import com.traceit.tracking_service.domain.TrackingHistory;
import com.traceit.tracking_service.dto.InitTrackingRequest;
import com.traceit.tracking_service.dto.LocationUpdateRequest;
import com.traceit.tracking_service.dto.NotificationTriggerRequest;
import com.traceit.tracking_service.dto.TrackingResponse;
import com.traceit.tracking_service.repository.TrackingHistoryRepository;
import com.traceit.tracking_service.repository.TrackingRepository;
import com.traceit.tracking_service.scheduler.LocationSimulator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

public class TrackingServiceTest {

    @Mock
    private TrackingRepository trackingRepository;

    @Mock
    private TrackingHistoryRepository trackingHistoryRepository;

    @Mock
    private NotificationClient notificationClient;

    @Mock
    private ShipmentClient shipmentClient;

    @InjectMocks
    private TrackingService trackingService;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        when(notificationClient.sendNotification(any())).thenReturn(ResponseEntity.ok().build());
        when(shipmentClient.verifyDeliveryOtp(any(), any())).thenReturn(ResponseEntity.ok().build());
    }

    @Test
    void initTracking_Success() {
        InitTrackingRequest req = new InitTrackingRequest();
        req.setShipmentId(10L);
        req.setTrackingNumber("SWIFT-1234");
        req.setCustomerId(5L);

        when(trackingRepository.save(any(Tracking.class))).thenAnswer(i -> {
            Tracking t = i.getArgument(0);
            t.setId(1L);
            return t;
        });
        when(trackingHistoryRepository.save(any(TrackingHistory.class))).thenAnswer(i -> i.getArgument(0));

        TrackingResponse response = trackingService.initTracking(req);

        assertThat(response).isNotNull();
        assertThat(response.getId()).isEqualTo(1L);
        assertThat(response.getTrackingNumber()).isEqualTo("SWIFT-1234");
        assertThat(response.getCurrentStatus()).isEqualTo("BOOKED");
        assertThat(response.getCurrentCheckpoint()).isEqualTo("Booked");
        assertThat(response.getCurrentLatitude()).isNotNull();
        assertThat(response.getCurrentLongitude()).isNotNull();

        verify(trackingRepository, times(1)).save(any(Tracking.class));
        verify(trackingHistoryRepository, times(1)).save(any(TrackingHistory.class));
    }

    @Test
    void getTrackingByNumber_Success() {
        Tracking tracking = new Tracking(10L, "SWIFT-1234", 5L, new BigDecimal("12.9716"), new BigDecimal("77.5946"), "BOOKED", "Booked");
        tracking.setId(1L);

        TrackingHistory history = new TrackingHistory(1L, new BigDecimal("12.9716"), new BigDecimal("77.5946"), "BOOKED", "Booked");

        when(trackingRepository.findByTrackingNumber("SWIFT-1234")).thenReturn(Optional.of(tracking));
        when(trackingHistoryRepository.findByTrackingIdOrderByRecordedAtAsc(1L)).thenReturn(List.of(history));

        TrackingResponse response = trackingService.getTrackingByNumber("SWIFT-1234");

        assertThat(response).isNotNull();
        assertThat(response.getTrackingNumber()).isEqualTo("SWIFT-1234");
        assertThat(response.getCurrentStatus()).isEqualTo("BOOKED");
        assertThat(response.getHistory()).hasSize(1);
        assertThat(response.getHistory().get(0).getCheckpointName()).isEqualTo("Booked");
    }

    @Test
    void scheduler_AdvancementLogic_StepByStep() {
        Tracking tracking = new Tracking(10L, "SWIFT-1234", 5L, new BigDecimal("12.9716"), new BigDecimal("77.5946"), "BOOKED", "Booked");
        tracking.setId(1L);

        when(trackingRepository.findByCurrentStatusNot("DELIVERED")).thenReturn(List.of(tracking));
        when(trackingRepository.findByTrackingNumber("SWIFT-1234")).thenReturn(Optional.of(tracking));
        when(trackingRepository.save(any(Tracking.class))).thenAnswer(i -> i.getArgument(0));
        when(trackingHistoryRepository.save(any(TrackingHistory.class))).thenAnswer(i -> i.getArgument(0));
        when(trackingHistoryRepository.findByTrackingIdOrderByRecordedAtAsc(1L)).thenReturn(Collections.emptyList());

        LocationSimulator simulator = new LocationSimulator(trackingService);
        simulator.simulateTelemetryUpdates();

        // After 1st advancement: from "Booked" -> "Origin Hub" / IN_TRANSIT
        assertThat(tracking.getCurrentCheckpoint()).isEqualTo("Origin Hub");
        assertThat(tracking.getCurrentStatus()).isEqualTo("IN_TRANSIT");
        assertThat(tracking.getCurrentLatitude()).isEqualTo(new BigDecimal("12.9716"));

        // 2nd advancement: from "Origin Hub" -> "In Transit"
        simulator.simulateTelemetryUpdates();
        assertThat(tracking.getCurrentCheckpoint()).isEqualTo("In Transit");
        assertThat(tracking.getCurrentStatus()).isEqualTo("IN_TRANSIT");

        // 3rd advancement: from "In Transit" -> "Regional Hub"
        simulator.simulateTelemetryUpdates();
        assertThat(tracking.getCurrentCheckpoint()).isEqualTo("Regional Hub");
        assertThat(tracking.getCurrentStatus()).isEqualTo("IN_TRANSIT");

        // 4th advancement: from "Regional Hub" -> "Out for Delivery"
        simulator.simulateTelemetryUpdates();
        assertThat(tracking.getCurrentCheckpoint()).isEqualTo("Out for Delivery");
        assertThat(tracking.getCurrentStatus()).isEqualTo("OUT_FOR_DELIVERY");

        // 5th advancement: DELIVERED requires OTP when called via manual update; verify direct DELIVERED with OTP works
        LocationUpdateRequest deliverReq = new LocationUpdateRequest(new BigDecimal("12.9716"), new BigDecimal("77.5946"), "DELIVERED", "Delivered");
        deliverReq.setDeliveryOtp("1234");
        deliverReq.setPodNotes("Left at reception");
        trackingService.updateLocationAndStatus("SWIFT-1234", deliverReq);
        assertThat(tracking.getCurrentCheckpoint()).isEqualTo("Delivered");
        assertThat(tracking.getCurrentStatus()).isEqualTo("DELIVERED");

        // Verify Feign notification client was invoked on each step
        verify(notificationClient, atLeast(5)).sendNotification(any(NotificationTriggerRequest.class));
        verify(shipmentClient, times(1)).verifyDeliveryOtp(eq("SWIFT-1234"), any());
    }

    @Test
    void updateTracking_CourierRoleCheck() {
        TrackingController controller = new TrackingController(trackingService);
        LocationUpdateRequest req = new LocationUpdateRequest(new BigDecimal("12.5"), new BigDecimal("77.5"), "IN_TRANSIT", "Test Hub");

        // 1. Missing role -> 403 Forbidden
        assertThatThrownBy(() -> controller.updateTracking("SWIFT-1234", req, null))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(e -> ((ResponseStatusException) e).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);

        // 2. Non-COURIER role (e.g. CUSTOMER) -> 403 Forbidden
        assertThatThrownBy(() -> controller.updateTracking("SWIFT-1234", req, "CUSTOMER"))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(e -> ((ResponseStatusException) e).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);

        // 3. COURIER role -> Allowed
        Tracking tracking = new Tracking(10L, "SWIFT-1234", 5L, new BigDecimal("12.0"), new BigDecimal("77.0"), "BOOKED", "Warehouse");
        tracking.setId(1L);

        when(trackingRepository.findByTrackingNumber("SWIFT-1234")).thenReturn(Optional.of(tracking));
        when(trackingRepository.save(any(Tracking.class))).thenAnswer(i -> i.getArgument(0));
        when(trackingHistoryRepository.save(any(TrackingHistory.class))).thenAnswer(i -> i.getArgument(0));
        when(trackingHistoryRepository.findByTrackingIdOrderByRecordedAtAsc(1L)).thenReturn(Collections.emptyList());

        ResponseEntity<TrackingResponse> response = controller.updateTracking("SWIFT-1234", req, "COURIER");
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getCurrentStatus()).isEqualTo("IN_TRANSIT");

        verify(notificationClient, times(1)).sendNotification(any(NotificationTriggerRequest.class));
    }

    @Test
    void updateLocationAndStatus_NotificationServiceFallback_StillUpdatesTracking() {
        Tracking tracking = new Tracking(10L, "SWIFT-1234", 5L, new BigDecimal("12.0"), new BigDecimal("77.0"), "BOOKED", "Warehouse");
        tracking.setId(1L);

        when(trackingRepository.findByTrackingNumber("SWIFT-1234")).thenReturn(Optional.of(tracking));
        when(trackingRepository.save(any(Tracking.class))).thenAnswer(i -> i.getArgument(0));
        when(trackingHistoryRepository.save(any(TrackingHistory.class))).thenAnswer(i -> i.getArgument(0));
        when(trackingHistoryRepository.findByTrackingIdOrderByRecordedAtAsc(1L)).thenReturn(Collections.emptyList());

        // Simulate notification-service failure (connection failure/timeout)
        when(notificationClient.sendNotification(any(NotificationTriggerRequest.class)))
                .thenThrow(new RuntimeException("Connection refused - notification-service is down"));

        LocationUpdateRequest req = new LocationUpdateRequest(new BigDecimal("13.0"), new BigDecimal("78.0"), "IN_TRANSIT", "En Route");
        TrackingResponse response = trackingService.updateLocationAndStatus("SWIFT-1234", req);

        assertThat(response).isNotNull();
        assertThat(response.getCurrentStatus()).isEqualTo("IN_TRANSIT");
        assertThat(response.getCurrentCheckpoint()).isEqualTo("En Route");
        assertThat(response.getCurrentLatitude()).isEqualTo(new BigDecimal("13.0"));
        assertThat(response.getCurrentLongitude()).isEqualTo(new BigDecimal("78.0"));

        verify(trackingRepository, times(1)).save(any(Tracking.class));
        verify(trackingHistoryRepository, times(1)).save(any(TrackingHistory.class));
        verify(notificationClient, times(1)).sendNotification(any(NotificationTriggerRequest.class));
    }

    @Test
    void updateLocationAndStatus_AlreadyDelivered_ThrowsConflict() {
        Tracking tracking = new Tracking(10L, "SWIFT-1234", 5L, new BigDecimal("12.0"), new BigDecimal("77.0"), "DELIVERED", "Delivered");
        tracking.setId(1L);

        when(trackingRepository.findByTrackingNumber("SWIFT-1234")).thenReturn(Optional.of(tracking));

        LocationUpdateRequest req = new LocationUpdateRequest(new BigDecimal("13.0"), new BigDecimal("78.0"), "DELIVERED", "Delivered");

        assertThatThrownBy(() -> trackingService.updateLocationAndStatus("SWIFT-1234", req))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(ex -> {
                    ResponseStatusException rse = (ResponseStatusException) ex;
                    assertThat(rse.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
                    assertThat(rse.getReason()).contains("already DELIVERED");
                });
        verify(trackingRepository, never()).save(any(Tracking.class));
    }

    @Test
    void updateLocationAndStatus_DeliveredWithoutOtp_ThrowsBadRequest() {
        Tracking tracking = new Tracking(10L, "SWIFT-1234", 5L, new BigDecimal("12.0"), new BigDecimal("77.0"), "OUT_FOR_DELIVERY", "Local Hub");
        tracking.setId(1L);
        when(trackingRepository.findByTrackingNumber("SWIFT-1234")).thenReturn(Optional.of(tracking));

        LocationUpdateRequest req = new LocationUpdateRequest(new BigDecimal("13.0"), new BigDecimal("78.0"), "DELIVERED", "Doorstep");

        assertThatThrownBy(() -> trackingService.updateLocationAndStatus("SWIFT-1234", req))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(ex -> {
                    ResponseStatusException rse = (ResponseStatusException) ex;
                    assertThat(rse.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(rse.getReason()).contains("delivery OTP is required");
                });
        verify(trackingRepository, never()).save(any(Tracking.class));
        verify(shipmentClient, never()).verifyDeliveryOtp(any(), any());
    }
}
