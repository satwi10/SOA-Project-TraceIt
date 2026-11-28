package com.traceit.shipment_service.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.traceit.shipment_service.client.TrackingClient;
import com.traceit.shipment_service.domain.Shipment;
import com.traceit.shipment_service.dto.BookingRequest;
import com.traceit.shipment_service.repository.ShipmentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
public class ShipmentControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ShipmentRepository shipmentRepository;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private TrackingClient trackingClient;

    private static final String GATEWAY_SECRET = "traceit-internal-gateway-secret-2026";

    @BeforeEach
    void setUp() {
        shipmentRepository.deleteAll();
    }

    @Test
    void testDirectAccessWithoutGatewaySecretRejectedWith403() throws Exception {
        BookingRequest request = new BookingRequest(1L, "123 Main St", "456 Oak St", "Heavy box");

        mockMvc.perform(post("/api/shipments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.error").value("Forbidden"));
    }

    @Test
    void testBookShipmentMissingUserIdHeaderReturns400() throws Exception {
        BookingRequest request = new BookingRequest(null, "123 Main St", "456 Oak St", "Heavy box");

        mockMvc.perform(post("/api/shipments")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Missing required X-User-Id header"));
    }

    @Test
    void testBookShipmentValidationFailureReturns400() throws Exception {
        BookingRequest request = new BookingRequest(null, "", "", "");

        mockMvc.perform(post("/api/shipments")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.errors").exists());
    }

    @Test
    void testBookShipmentSuccessReturns201() throws Exception {
        when(trackingClient.initTracking(any())).thenReturn(null);

        BookingRequest request = new BookingRequest(null, "123 Main St", "456 Oak St", "Books");

        mockMvc.perform(post("/api/shipments")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-Role", "ROLE_CUSTOMER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.trackingNumber").isString())
                .andExpect(jsonPath("$.status").value("BOOKED"))
                .andExpect(jsonPath("$.customerId").value(1));
    }

    @Test
    void testGetShipmentNotFoundReturns404() throws Exception {
        mockMvc.perform(get("/api/shipments/TRK-NONEXISTENT")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"));
    }

    @Test
    void testCustomerReadingAnotherCustomerShipmentForbiddenReturns403() throws Exception {
        Shipment shipment = new Shipment("TRK-CUSTOMER-1", 1L, "Pickup", "Delivery", "Doc", "BOOKED");
        shipmentRepository.save(shipment);

        // User 2 tries to read User 1's shipment
        mockMvc.perform(get("/api/shipments/TRK-CUSTOMER-1")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "2")
                        .header("X-Role", "ROLE_CUSTOMER"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.message").value("Access denied: You cannot view another customer's shipment data."));
    }

    @Test
    void testCourierOrAdminCanReadAnyShipmentReturns200() throws Exception {
        Shipment shipment = new Shipment("TRK-COURIER-READ", 1L, "Pickup", "Delivery", "Doc", "BOOKED");
        shipmentRepository.save(shipment);

        mockMvc.perform(get("/api/shipments/TRK-COURIER-READ")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "99")
                        .header("X-Role", "ROLE_COURIER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.trackingNumber").value("TRK-COURIER-READ"));
    }

    @Test
    void testCustomerReadingAnotherCustomerListForbiddenReturns403() throws Exception {
        mockMvc.perform(get("/api/shipments/customer/1")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "2")
                        .header("X-Role", "ROLE_CUSTOMER"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void testGetMyShipmentsReturns200() throws Exception {
        Shipment shipment = new Shipment("TRK-MY-1", 5L, "Pickup A", "Delivery B", "Electronics", "BOOKED");
        shipmentRepository.save(shipment);

        mockMvc.perform(get("/api/shipments/my-shipments")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].trackingNumber").value("TRK-MY-1"));
    }

    @Test
    void testGetAllShipmentsReturns200() throws Exception {
        Shipment shipment = new Shipment("TRK-ALL-1", 10L, "Pickup", "Delivery", "Item", "BOOKED");
        shipmentRepository.save(shipment);

        mockMvc.perform(get("/api/shipments")
                        .header("X-Gateway-Secret", GATEWAY_SECRET))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }
}
