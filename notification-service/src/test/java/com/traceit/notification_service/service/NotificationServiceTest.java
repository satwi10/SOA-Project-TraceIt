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

import static org.assertj.core.api.Assertions.assertThat;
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

        assertThat(response).isNotNull();
        assertThat(response.getId()).isEqualTo(1L);
        assertThat(response.getShipmentId()).isEqualTo(101L);
        assertThat(response.getCustomerId()).isEqualTo(202L);
        assertThat(response.getMessage()).isEqualTo("Package is on the way");
        assertThat(response.getChannel()).isEqualTo("EMAIL");
        assertThat(response.getStatus()).isEqualTo("SENT");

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

        assertThat(response).isNotNull();
        assertThat(response.getId()).isEqualTo(2L);
        assertThat(response.getMessage()).isEqualTo("Your shipment (ID: 101) is now OUT_FOR_DELIVERY at Local Hub.");
        assertThat(response.getChannel()).isEqualTo("EMAIL");
        assertThat(response.getStatus()).isEqualTo("SENT");

        verify(notificationRepository, times(1)).save(any(Notification.class));
    }

    @Test
    void getNotificationsByCustomerId_Success() {
        Notification n = new Notification(101L, 202L, "Order placed", "EMAIL", "SENT");
        n.setId(1L);

        when(notificationRepository.findByCustomerIdOrderByCreatedAtDesc(202L)).thenReturn(Collections.singletonList(n));

        List<NotificationResponse> list = notificationService.getNotificationsByCustomerId(202L);

        assertThat(list).isNotNull().hasSize(1);
        assertThat(list.get(0).getShipmentId()).isEqualTo(101L);
        assertThat(list.get(0).getCustomerId()).isEqualTo(202L);
    }

    @Test
    void getNotificationsByShipmentId_Success() {
        Notification n = new Notification(101L, 202L, "Order placed", "EMAIL", "SENT");
        n.setId(1L);

        when(notificationRepository.findByShipmentId(101L)).thenReturn(Collections.singletonList(n));

        List<NotificationResponse> list = notificationService.getNotificationsByShipmentId(101L);

        assertThat(list).isNotNull().hasSize(1);
        assertThat(list.get(0).getCustomerId()).isEqualTo(202L);
    }
}
