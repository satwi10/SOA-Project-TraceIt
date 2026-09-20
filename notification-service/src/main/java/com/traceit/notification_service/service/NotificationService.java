package com.traceit.notification_service.service;

import com.traceit.notification_service.domain.Notification;
import com.traceit.notification_service.dto.NotificationRequest;
import com.traceit.notification_service.dto.NotificationResponse;
import com.traceit.notification_service.repository.NotificationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final NotificationRepository notificationRepository;

    public NotificationService(NotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
    }

    public NotificationResponse sendNotification(NotificationRequest request) {
        String channel = (request.getChannel() != null && !request.getChannel().isEmpty()) ? request.getChannel() : "EMAIL";
        
        String message = request.getMessage();
        if (message == null || message.trim().isEmpty()) {
            StringBuilder sb = new StringBuilder();
            sb.append("Your shipment (ID: ").append(request.getShipmentId()).append(") is now ").append(request.getStatus());
            if (request.getCheckpointName() != null && !request.getCheckpointName().trim().isEmpty()) {
                sb.append(" at ").append(request.getCheckpointName());
            }
            sb.append(".");
            message = sb.toString();
        }

        // Simulate notification dispatch
        log.info("[SIMULATED DISPATCH] Channel: {} | Customer: {} | Shipment: {} | Status: {} | Message: {}",
                channel, request.getCustomerId(), request.getShipmentId(), request.getStatus(), message);

        Notification notification = new Notification(
                request.getShipmentId(),
                request.getCustomerId(),
                message,
                channel,
                "SENT"
        );

        Notification saved = notificationRepository.save(notification);
        return new NotificationResponse(saved);
    }

    public List<NotificationResponse> getNotificationsByCustomerId(Long customerId) {
        return notificationRepository.findByCustomerIdOrderByCreatedAtDesc(customerId)
                .stream()
                .map(NotificationResponse::new)
                .collect(Collectors.toList());
    }

    public List<NotificationResponse> getNotificationsByShipmentId(Long shipmentId) {
        return notificationRepository.findByShipmentId(shipmentId)
                .stream()
                .map(NotificationResponse::new)
                .collect(Collectors.toList());
    }
}
