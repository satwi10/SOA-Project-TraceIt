package com.traceit.tracking_service.service;

import com.traceit.tracking_service.client.NotificationClient;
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

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

public class TrackingServiceTest {

    @Mock
    private TrackingRepository trackingRepository;

    @Mock
    private TrackingHistoryRepository trackingHistoryRepository;

    @Mock
    private NotificationClient notificationClient;

    @InjectMocks
    private TrackingService trackingService;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        when(notificationClient.sendNotification(any())).thenReturn(ResponseEntity.ok().build());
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

        assertNotNull(response);
        assertEquals(1L, response.getId());
        assertEquals("SWIFT-1234", response.getTrackingNumber());
        assertEquals("BOOKED", response.getCurrentStatus());
        assertEquals("Booked", response.getCurrentCheckpoint());
        assertNotNull(response.getCurrentLatitude());
        assertNotNull(response.getCurrentLongitude());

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

        assertNotNull(response);
        assertEquals("SWIFT-1234", response.getTrackingNumber());
        assertEquals("BOOKED", response.getCurrentStatus());
        assertEquals(1, response.getHistory().size());
        assertEquals("Booked", response.getHistory().get(0).getCheckpointName());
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
        assertEquals("Origin Hub", tracking.getCurrentCheckpoint());
        assertEquals("IN_TRANSIT", tracking.getCurrentStatus());
        assertEquals(new BigDecimal("12.9716"), tracking.getCurrentLatitude());

        // 2nd advancement: from "Origin Hub" -> "In Transit"
        simulator.simulateTelemetryUpdates();
        assertEquals("In Transit", tracking.getCurrentCheckpoint());
        assertEquals("IN_TRANSIT", tracking.getCurrentStatus());

        // 3rd advancement: from "In Transit" -> "Regional Hub"
        simulator.simulateTelemetryUpdates();
        assertEquals("Regional Hub", tracking.getCurrentCheckpoint());
        assertEquals("IN_TRANSIT", tracking.getCurrentStatus());

        // 4th advancement: from "Regional Hub" -> "Out for Delivery"
        simulator.simulateTelemetryUpdates();
        assertEquals("Out for Delivery", tracking.getCurrentCheckpoint());
        assertEquals("OUT_FOR_DELIVERY", tracking.getCurrentStatus());

        // 5th advancement: from "Out for Delivery" -> "Delivered"
        simulator.simulateTelemetryUpdates();
        assertEquals("Delivered", tracking.getCurrentCheckpoint());
        assertEquals("DELIVERED", tracking.getCurrentStatus());

        // Verify Feign notification client was invoked on each step
        verify(notificationClient, atLeast(5)).sendNotification(any(NotificationTriggerRequest.class));
    }

    @Test
    void updateTracking_CourierRoleCheck() {
        TrackingController controller = new TrackingController(trackingService);
        LocationUpdateRequest req = new LocationUpdateRequest(new BigDecimal("12.5"), new BigDecimal("77.5"), "IN_TRANSIT", "Test Hub");

        // 1. Missing role -> 403 Forbidden
        ResponseStatusException ex1 = assertThrows(ResponseStatusException.class, () -> {
            controller.updateTracking("SWIFT-1234", req, null);
        });
        assertEquals(HttpStatus.FORBIDDEN, ex1.getStatusCode());

        // 2. Non-COURIER role (e.g. CUSTOMER) -> 403 Forbidden
        ResponseStatusException ex2 = assertThrows(ResponseStatusException.class, () -> {
            controller.updateTracking("SWIFT-1234", req, "CUSTOMER");
        });
        assertEquals(HttpStatus.FORBIDDEN, ex2.getStatusCode());

        // 3. COURIER role -> Allowed
        Tracking tracking = new Tracking(10L, "SWIFT-1234", 5L, new BigDecimal("12.0"), new BigDecimal("77.0"), "BOOKED", "Warehouse");
        tracking.setId(1L);

        when(trackingRepository.findByTrackingNumber("SWIFT-1234")).thenReturn(Optional.of(tracking));
        when(trackingRepository.save(any(Tracking.class))).thenAnswer(i -> i.getArgument(0));
        when(trackingHistoryRepository.save(any(TrackingHistory.class))).thenAnswer(i -> i.getArgument(0));
        when(trackingHistoryRepository.findByTrackingIdOrderByRecordedAtAsc(1L)).thenReturn(Collections.emptyList());

        ResponseEntity<TrackingResponse> response = controller.updateTracking("SWIFT-1234", req, "COURIER");
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("IN_TRANSIT", response.getBody().getCurrentStatus());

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

        assertNotNull(response);
        assertEquals("IN_TRANSIT", response.getCurrentStatus());
        assertEquals("En Route", response.getCurrentCheckpoint());
        assertEquals(new BigDecimal("13.0"), response.getCurrentLatitude());
        assertEquals(new BigDecimal("78.0"), response.getCurrentLongitude());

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

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> {
            trackingService.updateLocationAndStatus("SWIFT-1234", req);
        });

        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        assertTrue(ex.getReason().contains("already DELIVERED"));
        verify(trackingRepository, never()).save(any(Tracking.class));
    }
}
