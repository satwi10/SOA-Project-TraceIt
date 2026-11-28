package com.traceit.shipment_service.service;

import com.traceit.shipment_service.client.TrackingClient;
import com.traceit.shipment_service.domain.Shipment;
import com.traceit.shipment_service.dto.BookingRequest;
import com.traceit.shipment_service.dto.InitTrackingRequest;
import com.traceit.shipment_service.dto.ShipmentResponse;
import com.traceit.shipment_service.dto.VerifyOtpRequest;
import com.traceit.shipment_service.exception.BadRequestException;
import com.traceit.shipment_service.exception.ResourceNotFoundException;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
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

        assertThat(response).isNotNull();
        assertThat(response.getId()).isEqualTo(100L);
        assertThat(response.getCustomerId()).isEqualTo(10L);
        assertThat(response.getTrackingNumber()).startsWith("SWIFT-");
        assertThat(response.getStatus()).isEqualTo("BOOKED");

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

        assertThat(response).isNotNull();
        assertThat(response.getId()).isEqualTo(101L);
        assertThat(response.getCustomerId()).isEqualTo(10L);
        assertThat(response.getStatus()).isEqualTo("BOOKED");

        verify(shipmentRepository, times(1)).save(any(Shipment.class));
        verify(trackingClient, times(1)).initTracking(any(InitTrackingRequest.class));
    }

    @Test
    void getShipmentByTrackingNumber_Success() {
        Shipment shipment = new Shipment("SWIFT-12345678", 5L, "Pickup Point", "Drop Point", "Books", "BOOKED");
        shipment.setId(1L);

        when(shipmentRepository.findByTrackingNumber("SWIFT-12345678")).thenReturn(Optional.of(shipment));

        ShipmentResponse response = shipmentService.getShipmentByTrackingNumber("SWIFT-12345678");

        assertThat(response).isNotNull();
        assertThat(response.getTrackingNumber()).isEqualTo("SWIFT-12345678");
        assertThat(response.getCustomerId()).isEqualTo(5L);
    }

    @Test
    void getShipmentsByCustomerId_Success() {
        Shipment shipment = new Shipment("SWIFT-12345678", 5L, "Pickup Point", "Drop Point", "Books", "BOOKED");
        shipment.setId(1L);

        when(shipmentRepository.findByCustomerId(5L)).thenReturn(Collections.singletonList(shipment));

        List<ShipmentResponse> list = shipmentService.getShipmentsByCustomerId(5L);

        assertThat(list).isNotNull().hasSize(1);
        assertThat(list.get(0).getTrackingNumber()).isEqualTo("SWIFT-12345678");
    }

    @Test
    void bookShipment_NullAuthenticatedUserId_ThrowsIllegalArgumentException() {
        BookingRequest request = new BookingRequest(null, "Hub A", "Dest B", "Parcel");

        assertThatThrownBy(() -> shipmentService.bookShipment(request, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Authenticated Customer ID is required");
        verify(shipmentRepository, never()).save(any(Shipment.class));
    }

    @Test
    void getShipmentByTrackingNumber_NotFound_ThrowsResourceNotFoundException() {
        when(shipmentRepository.findByTrackingNumber("SWIFT-MISSING")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> shipmentService.getShipmentByTrackingNumber("SWIFT-MISSING"))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("SWIFT-MISSING");
    }

    @Test
    void getAllShipments_ReturnsAllMappedShipments() {
        Shipment s1 = new Shipment("SWIFT-111", 1L, "A", "B", "Box 1", "BOOKED");
        Shipment s2 = new Shipment("SWIFT-222", 2L, "C", "D", "Box 2", "IN_TRANSIT");
        when(shipmentRepository.findAll()).thenReturn(List.of(s1, s2));

        List<ShipmentResponse> result = shipmentService.getAllShipments();

        assertThat(result).hasSize(2);
        assertThat(result).extracting(ShipmentResponse::getTrackingNumber)
                .containsExactly("SWIFT-111", "SWIFT-222");
    }

    @Test
    void updateStatus_Success() {
        Shipment shipment = new Shipment("SWIFT-999", 5L, "A", "B", "Books", "BOOKED");
        shipment.setId(9L);
        when(shipmentRepository.findByTrackingNumber("SWIFT-999")).thenReturn(Optional.of(shipment));
        when(shipmentRepository.save(any(Shipment.class))).thenAnswer(inv -> inv.getArgument(0));

        ShipmentResponse updated = shipmentService.updateStatus("SWIFT-999", "DELIVERED");

        assertThat(updated.getStatus()).isEqualTo("DELIVERED");
        verify(shipmentRepository).save(shipment);
    }

    @Test
    void updateStatus_NotFound_ThrowsResourceNotFoundException() {
        when(shipmentRepository.findByTrackingNumber("SWIFT-NONE")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> shipmentService.updateStatus("SWIFT-NONE", "DELIVERED"))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("SWIFT-NONE");
    }

    @Test
    void verifyOtpAndMarkDelivered_ValidOtp_MarksDeliveredAndSavesPodNotes() {
        Shipment shipment = new Shipment("SWIFT-OTP-1", 5L, "A", "B", "Books", "OUT_FOR_DELIVERY");
        shipment.setDeliveryOtp("4829");
        when(shipmentRepository.findByTrackingNumber("SWIFT-OTP-1")).thenReturn(Optional.of(shipment));
        when(shipmentRepository.save(any(Shipment.class))).thenAnswer(inv -> inv.getArgument(0));

        ShipmentResponse result = shipmentService.verifyOtpAndMarkDelivered(
                "SWIFT-OTP-1", new VerifyOtpRequest("4829", "Handed to recipient"));

        assertThat(result.getStatus()).isEqualTo("DELIVERED");
        assertThat(result.getPodNotes()).isEqualTo("Handed to recipient");
        assertThat(result.getDeliveredAt()).isNotNull();
        assertThat(result.getDeliveryOtp()).isNull();
    }

    @Test
    void verifyOtpAndMarkDelivered_InvalidOtp_ThrowsBadRequest() {
        Shipment shipment = new Shipment("SWIFT-OTP-2", 5L, "A", "B", "Books", "OUT_FOR_DELIVERY");
        shipment.setDeliveryOtp("4829");
        when(shipmentRepository.findByTrackingNumber("SWIFT-OTP-2")).thenReturn(Optional.of(shipment));

        assertThatThrownBy(() -> shipmentService.verifyOtpAndMarkDelivered(
                "SWIFT-OTP-2", new VerifyOtpRequest("0000", "Wrong")))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Invalid 4-digit delivery OTP");
        verify(shipmentRepository, never()).save(any(Shipment.class));
    }
}
