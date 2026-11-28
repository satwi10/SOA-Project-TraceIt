package com.traceit.notification_service.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.traceit.notification_service.domain.Notification;
import com.traceit.notification_service.dto.NotificationRequest;
import com.traceit.notification_service.repository.NotificationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
public class NotificationControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private ObjectMapper objectMapper;

    private static final String GATEWAY_SECRET = "traceit-internal-gateway-secret-2026";

    @BeforeEach
    void setUp() {
        notificationRepository.deleteAll();
    }

    @Test
    void testDirectAccessWithoutGatewaySecretRejectedWith403() throws Exception {
        NotificationRequest request = new NotificationRequest(1L, 10L, "BOOKED", "Warehouse", "Shipment booked", "EMAIL");

        mockMvc.perform(post("/api/notifications")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.error").value("Forbidden"));
    }

    @Test
    void testSendNotificationSuccessReturns201() throws Exception {
        NotificationRequest request = new NotificationRequest(1L, 10L, "BOOKED", "Origin", "Shipment booked", "EMAIL");

        mockMvc.perform(post("/api/notifications")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.shipmentId").value(1))
                .andExpect(jsonPath("$.status").value("SENT"));
    }

    @Test
    void testSendNotificationValidationFailureReturns400() throws Exception {
        NotificationRequest request = new NotificationRequest(null, null, "", null, null, "INVALID_CHANNEL");

        mockMvc.perform(post("/api/notifications")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.errors").exists());
    }

    @Test
    void testGetShipmentNotificationsSuccessReturns200() throws Exception {
        Notification notification = new Notification(10L, 5L, "Shipment dispatched", "EMAIL", "SENT");
        notificationRepository.save(notification);

        mockMvc.perform(get("/api/notifications/shipment/10")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "5")
                        .header("X-Role", "ROLE_CUSTOMER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].shipmentId").value(10))
                .andExpect(jsonPath("$[0].customerId").value(5));
    }

    @Test
    void testCustomerReadingAnotherCustomerNotificationsForbiddenReturns403() throws Exception {
        Notification notification = new Notification(15L, 5L, "Update", "EMAIL", "SENT");
        notificationRepository.save(notification);

        // User 99 tries to read shipment 15's notifications belonging to customer 5
        mockMvc.perform(get("/api/notifications/shipment/15")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "99")
                        .header("X-Role", "ROLE_CUSTOMER"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.message").value("Access denied: You cannot view notifications for another customer's shipment."));
    }

    @Test
    void testCourierReadingAnyCustomerNotificationsReturns200() throws Exception {
        Notification notification = new Notification(20L, 5L, "Update", "EMAIL", "SENT");
        notificationRepository.save(notification);

        mockMvc.perform(get("/api/notifications/shipment/20")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "99")
                        .header("X-Role", "ROLE_COURIER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].shipmentId").value(20));
    }

    @Test
    void testGetMyNotificationsMissingUserIdReturns400() throws Exception {
        mockMvc.perform(get("/api/notifications/my-notifications")
                        .header("X-Gateway-Secret", GATEWAY_SECRET))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Missing required X-User-Id header"));
    }

    @Test
    void testGetMyNotificationsSuccessReturns200() throws Exception {
        Notification notification = new Notification(30L, 7L, "Package delivered", "SMS", "SENT");
        notificationRepository.save(notification);

        mockMvc.perform(get("/api/notifications/my-notifications")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "7"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].customerId").value(7))
                .andExpect(jsonPath("$[0].message").value("Package delivered"));
    }
}
