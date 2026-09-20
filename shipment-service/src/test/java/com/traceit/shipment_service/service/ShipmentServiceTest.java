package com.traceit.shipment_service.service;

import com.traceit.shipment_service.client.TrackingClient;
import com.traceit.shipment_service.domain.Shipment;
import com.traceit.shipment_service.dto.BookingRequest;
import com.traceit.shipment_service.dto.InitTrackingRequest;
import com.traceit.shipment_service.dto.ShipmentResponse;
import com.traceit.shipment_service.repository.ShipmentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.http.ResponseEntity;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

public class ShipmentServiceTest {

    @Mock
    private ShipmentRepository shipmentRepository;

    @Mock
    private TrackingClient trackingClient;

    @InjectMocks
    private ShipmentService shipmentService;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
    }

    @Test
    void bookShipment_Success() {
        BookingRequest request = new BookingRequest(10L, "New York Hub", "Boston Delivery Office", "Electronics (2.5kg)");

        when(shipmentRepository.save(any(Shipment.class))).thenAnswer(invocation -> {
            Shipment s = invocation.getArgument(0);
            s.setId(100L);
            return s;
        });
        when(trackingClient.initTracking(any(InitTrackingRequest.class))).thenReturn(ResponseEntity.ok().build());

        ShipmentResponse response = shipmentService.bookShipment(request, 10L);

        assertNotNull(response);
        assertEquals(100L, response.getId());
        assertEquals(10L, response.getCustomerId());
        assertTrue(response.getTrackingNumber().startsWith("SWIFT-"));
        assertEquals("BOOKED", response.getStatus());

        verify(shipmentRepository, times(1)).save(any(Shipment.class));
        verify(trackingClient, times(1)).initTracking(any(InitTrackingRequest.class));
    }

    @Test
    void bookShipment_TrackingServiceFallback_StillSavesShipment() {
        BookingRequest request = new BookingRequest(10L, "New York Hub", "Boston Delivery Office", "Electronics (2.5kg)");

        when(shipmentRepository.save(any(Shipment.class))).thenAnswer(invocation -> {
            Shipment s = invocation.getArgument(0);
            s.setId(101L);
            return s;
        });
        when(trackingClient.initTracking(any(InitTrackingRequest.class))).thenThrow(new RuntimeException("Connection refused - tracking service down"));

        ShipmentResponse response = shipmentService.bookShipment(request, 10L);

        assertNotNull(response);
        assertEquals(101L, response.getId());
        assertEquals(10L, response.getCustomerId());
        assertEquals("BOOKED", response.getStatus());

        verify(shipmentRepository, times(1)).save(any(Shipment.class));
        verify(trackingClient, times(1)).initTracking(any(InitTrackingRequest.class));
    }

    @Test
    void getShipmentByTrackingNumber_Success() {
        Shipment shipment = new Shipment("SWIFT-12345678", 5L, "Pickup Point", "Drop Point", "Books", "BOOKED");
        shipment.setId(1L);

        when(shipmentRepository.findByTrackingNumber("SWIFT-12345678")).thenReturn(Optional.of(shipment));

        ShipmentResponse response = shipmentService.getShipmentByTrackingNumber("SWIFT-12345678");

        assertNotNull(response);
        assertEquals("SWIFT-12345678", response.getTrackingNumber());
        assertEquals(5L, response.getCustomerId());
    }

    @Test
    void getShipmentsByCustomerId_Success() {
        Shipment shipment = new Shipment("SWIFT-12345678", 5L, "Pickup Point", "Drop Point", "Books", "BOOKED");
        shipment.setId(1L);

        when(shipmentRepository.findByCustomerId(5L)).thenReturn(Collections.singletonList(shipment));

        List<ShipmentResponse> list = shipmentService.getShipmentsByCustomerId(5L);

        assertNotNull(list);
        assertEquals(1, list.size());
        assertEquals("SWIFT-12345678", list.get(0).getTrackingNumber());
    }
}
