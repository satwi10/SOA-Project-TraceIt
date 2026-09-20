package com.traceit.notification_service.controller;

import com.traceit.notification_service.dto.NotificationRequest;
import com.traceit.notification_service.dto.NotificationResponse;
import com.traceit.notification_service.service.NotificationService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @PostMapping
    public ResponseEntity<NotificationResponse> sendNotification(@RequestBody NotificationRequest request) {
        NotificationResponse response = notificationService.sendNotification(request);
        return new ResponseEntity<>(response, HttpStatus.CREATED);
    }

    @GetMapping("/shipment/{shipmentId}")
    public ResponseEntity<List<NotificationResponse>> getShipmentNotifications(@PathVariable Long shipmentId) {
        return ResponseEntity.ok(notificationService.getNotificationsByShipmentId(shipmentId));
    }

    @GetMapping("/my-notifications")
    public ResponseEntity<?> getMyNotifications(
            @RequestHeader(value = "X-User-Id", required = false) String userIdHeader
    ) {
        if (userIdHeader == null || userIdHeader.trim().isEmpty()) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("Missing required X-User-Id header");
        }
        try {
            Long userId = Long.parseLong(userIdHeader.trim());
            return ResponseEntity.ok(notificationService.getNotificationsByCustomerId(userId));
        } catch (NumberFormatException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("Invalid X-User-Id format");
        }
    }
}
