package com.traceit.tracking_service.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.traceit.tracking_service.client.NotificationClient;
import com.traceit.tracking_service.client.ShipmentClient;
import com.traceit.tracking_service.domain.Tracking;
import com.traceit.tracking_service.dto.InitTrackingRequest;
import com.traceit.tracking_service.dto.LocationUpdateRequest;
import com.traceit.tracking_service.repository.TrackingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
public class TrackingControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TrackingRepository trackingRepository;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private NotificationClient notificationClient;

    @MockitoBean
    private ShipmentClient shipmentClient;

    private static final String GATEWAY_SECRET = "traceit-internal-gateway-secret-2026";

    @BeforeEach
    void setUp() {
        trackingRepository.deleteAll();
    }

    @Test
    void testDirectAccessWithoutGatewaySecretRejectedWith403() throws Exception {
        InitTrackingRequest req = new InitTrackingRequest(1L, "TRK-DIRECT", 1L, "Hub");

        mockMvc.perform(post("/api/tracking/init")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.error").value("Forbidden"));
    }

    @Test
    void testInitTrackingSuccessReturns201() throws Exception {
        InitTrackingRequest req = new InitTrackingRequest(10L, "TRK-INIT-1", 100L, "Warehouse");
        req.setLatitude(new BigDecimal("12.9716"));
        req.setLongitude(new BigDecimal("77.5946"));

        mockMvc.perform(post("/api/tracking/init")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.trackingNumber").value("TRK-INIT-1"))
                .andExpect(jsonPath("$.currentStatus").value("BOOKED"));
    }

    @Test
    void testInitTrackingValidationFailureReturns400() throws Exception {
        InitTrackingRequest req = new InitTrackingRequest(null, "", null, null);

        mockMvc.perform(post("/api/tracking/init")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.errors").exists());
    }

    @Test
    void testUpdateTrackingWithCustomerRoleForbiddenReturns403() throws Exception {
        LocationUpdateRequest req = new LocationUpdateRequest(
                new BigDecimal("13.0827"), new BigDecimal("80.2707"), "IN_TRANSIT", "Hub B");

        mockMvc.perform(patch("/api/tracking/TRK-001/update")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-Role", "ROLE_CUSTOMER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isForbidden());
    }

    @Test
    void testUpdateTrackingInvalidLatitudeLongitudeReturns400() throws Exception {
        // Lat > 90 and Long > 180
        LocationUpdateRequest req = new LocationUpdateRequest(
                new BigDecimal("95.0000"), new BigDecimal("190.0000"), "IN_TRANSIT", "Invalid Coordinates");

        mockMvc.perform(patch("/api/tracking/TRK-001/update")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-Role", "ROLE_COURIER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.errors").exists());
    }

    @Test
    void testUpdateTrackingInvalidStatusReturns400() throws Exception {
        LocationUpdateRequest req = new LocationUpdateRequest(
                new BigDecimal("10.0000"), new BigDecimal("20.0000"), "INVALID_STATUS", "Invalid");

        mockMvc.perform(patch("/api/tracking/TRK-001/update")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-Role", "ROLE_COURIER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void testUpdateTrackingUnknownTrackingNumberReturns404() throws Exception {
        LocationUpdateRequest req = new LocationUpdateRequest(
                new BigDecimal("12.0000"), new BigDecimal("77.0000"), "IN_TRANSIT", "Hub A");

        mockMvc.perform(patch("/api/tracking/NONEXISTENT-TRK/update")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-Role", "ROLE_COURIER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void testUpdateTrackingSuccessWithCourierRoleReturns200() throws Exception {
        when(notificationClient.sendNotification(any())).thenReturn(null);

        Tracking tracking = new Tracking(1L, "TRK-SUCCESS-1", 50L, new BigDecimal("12.0"), new BigDecimal("77.0"), "BOOKED", "Origin");
        trackingRepository.save(tracking);

        LocationUpdateRequest req = new LocationUpdateRequest(
                new BigDecimal("12.5000"), new BigDecimal("77.5000"), "IN_TRANSIT", "Midpoint Hub");

        mockMvc.perform(patch("/api/tracking/TRK-SUCCESS-1/update")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-Role", "ROLE_COURIER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentStatus").value("IN_TRANSIT"))
                .andExpect(jsonPath("$.currentCheckpoint").value("Midpoint Hub"));
    }

    @Test
    void testUpdateTrackingAfterDeliveredConflictReturns409() throws Exception {
        Tracking tracking = new Tracking(2L, "TRK-DELIVERED-1", 50L, new BigDecimal("12.0"), new BigDecimal("77.0"), "DELIVERED", "Customer Doorstep");
        trackingRepository.save(tracking);

        LocationUpdateRequest req = new LocationUpdateRequest(
                new BigDecimal("12.5000"), new BigDecimal("77.5000"), "IN_TRANSIT", "Post-delivery attempt");

        mockMvc.perform(patch("/api/tracking/TRK-DELIVERED-1/update")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-Role", "ROLE_COURIER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("Conflict"))
                .andExpect(jsonPath("$.message").value("Shipment TRK-DELIVERED-1 is already DELIVERED and cannot receive further telemetry updates."));
    }

    @Test
    void testGetTrackingSuccessReturns200() throws Exception {
        Tracking tracking = new Tracking(3L, "TRK-VIEW-1", 10L, new BigDecimal("12.0"), new BigDecimal("77.0"), "BOOKED", "Warehouse");
        trackingRepository.save(tracking);

        mockMvc.perform(get("/api/tracking/TRK-VIEW-1")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "10")
                        .header("X-Role", "ROLE_CUSTOMER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.trackingNumber").value("TRK-VIEW-1"))
                .andExpect(jsonPath("$.currentStatus").value("BOOKED"));
    }

    @Test
    void testGetTrackingCustomerReadingAnotherCustomerTrackingForbiddenReturns403() throws Exception {
        Tracking tracking = new Tracking(4L, "TRK-ISOLATE-1", 10L, new BigDecimal("12.0"), new BigDecimal("77.0"), "BOOKED", "Warehouse");
        trackingRepository.save(tracking);

        // User 20 attempts to view User 10's tracking
        mockMvc.perform(get("/api/tracking/TRK-ISOLATE-1")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "20")
                        .header("X-Role", "ROLE_CUSTOMER"))
                .andExpect(status().isForbidden());
    }
}
