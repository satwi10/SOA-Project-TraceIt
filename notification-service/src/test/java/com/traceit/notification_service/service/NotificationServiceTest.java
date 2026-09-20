package com.traceit.notification_service.service;

import com.traceit.notification_service.domain.Notification;
import com.traceit.notification_service.dto.NotificationRequest;
import com.traceit.notification_service.dto.NotificationResponse;
import com.traceit.notification_service.repository.NotificationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

public class NotificationServiceTest {

    @Mock
    private NotificationRepository notificationRepository;

    @InjectMocks
    private NotificationService notificationService;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
    }

    @Test
    void sendNotification_WithRawMessage_Success() {
        NotificationRequest request = new NotificationRequest(101L, 202L, "IN_TRANSIT", "Regional Hub", "Package is on the way", "EMAIL");

        when(notificationRepository.save(any(Notification.class))).thenAnswer(invocation -> {
            Notification n = invocation.getArgument(0);
            n.setId(1L);
            return n;
        });

        NotificationResponse response = notificationService.sendNotification(request);

        assertNotNull(response);
        assertEquals(1L, response.getId());
        assertEquals(101L, response.getShipmentId());
        assertEquals(202L, response.getCustomerId());
        assertEquals("Package is on the way", response.getMessage());
        assertEquals("EMAIL", response.getChannel());
        assertEquals("SENT", response.getStatus());

        verify(notificationRepository, times(1)).save(any(Notification.class));
    }

    @Test
    void sendNotification_AutoComposesMessage_Success() {
        NotificationRequest request = new NotificationRequest();
        request.setShipmentId(101L);
        request.setCustomerId(202L);
        request.setStatus("OUT_FOR_DELIVERY");
        request.setCheckpointName("Local Hub");

        when(notificationRepository.save(any(Notification.class))).thenAnswer(invocation -> {
            Notification n = invocation.getArgument(0);
            n.setId(2L);
            return n;
        });

        NotificationResponse response = notificationService.sendNotification(request);

        assertNotNull(response);
        assertEquals(2L, response.getId());
        assertEquals("Your shipment (ID: 101) is now OUT_FOR_DELIVERY at Local Hub.", response.getMessage());
        assertEquals("EMAIL", response.getChannel());
        assertEquals("SENT", response.getStatus());

        verify(notificationRepository, times(1)).save(any(Notification.class));
    }

    @Test
    void getNotificationsByCustomerId_Success() {
        Notification n = new Notification(101L, 202L, "Order placed", "EMAIL", "SENT");
        n.setId(1L);

        when(notificationRepository.findByCustomerIdOrderByCreatedAtDesc(202L)).thenReturn(Collections.singletonList(n));

        List<NotificationResponse> list = notificationService.getNotificationsByCustomerId(202L);

        assertNotNull(list);
        assertEquals(1, list.size());
        assertEquals(101L, list.get(0).getShipmentId());
        assertEquals(202L, list.get(0).getCustomerId());
    }

    @Test
    void getNotificationsByShipmentId_Success() {
        Notification n = new Notification(101L, 202L, "Order placed", "EMAIL", "SENT");
        n.setId(1L);

        when(notificationRepository.findByShipmentId(101L)).thenReturn(Collections.singletonList(n));

        List<NotificationResponse> list = notificationService.getNotificationsByShipmentId(101L);

        assertNotNull(list);
        assertEquals(1, list.size());
        assertEquals(202L, list.get(0).getCustomerId());
    }
}
