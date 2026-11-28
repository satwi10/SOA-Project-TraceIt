package com.traceit.notification_service.controller;

import com.traceit.notification_service.dto.NotificationRequest;
import com.traceit.notification_service.dto.NotificationResponse;
import com.traceit.notification_service.service.NotificationService;
import com.traceit.notification_service.exception.BadRequestException;
import com.traceit.notification_service.exception.ForbiddenException;
import jakarta.validation.Valid;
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
    public ResponseEntity<NotificationResponse> sendNotification(@Valid @RequestBody NotificationRequest request) {
        NotificationResponse response = notificationService.sendNotification(request);
        return new ResponseEntity<>(response, HttpStatus.CREATED);
    }

    @GetMapping("/shipment/{shipmentId}")
    public ResponseEntity<List<NotificationResponse>> getShipmentNotifications(
            @PathVariable Long shipmentId,
            @RequestHeader(value = "X-User-Id", required = false) String userIdHeader,
            @RequestHeader(value = "X-Role", required = false) String roleHeader
    ) {
        List<NotificationResponse> list = notificationService.getNotificationsByShipmentId(shipmentId);
        if (userIdHeader != null && !userIdHeader.trim().isEmpty() && !list.isEmpty()) {
            try {
                Long authUserId = Long.parseLong(userIdHeader.trim());
                boolean isPrivileged = roleHeader != null && (
                        roleHeader.equalsIgnoreCase("ADMIN") || roleHeader.equalsIgnoreCase("ROLE_ADMIN")
                        || roleHeader.equalsIgnoreCase("COURIER") || roleHeader.equalsIgnoreCase("ROLE_COURIER"));
                if (!isPrivileged && list.stream().anyMatch(n -> !authUserId.equals(n.getCustomerId()))) {
                    throw new ForbiddenException("Access denied: You cannot view notifications for another customer's shipment.");
                }
            } catch (NumberFormatException ignored) {}
        }
        return ResponseEntity.ok(list);
    }

    @GetMapping("/customer/{customerId}")
    public ResponseEntity<List<NotificationResponse>> getCustomerNotifications(
            @PathVariable Long customerId,
            @RequestHeader(value = "X-User-Id", required = false) String userIdHeader,
            @RequestHeader(value = "X-Role", required = false) String roleHeader
    ) {
        if (userIdHeader != null && !userIdHeader.trim().isEmpty()) {
            try {
                Long authUserId = Long.parseLong(userIdHeader.trim());
                boolean isPrivileged = roleHeader != null && (
                        roleHeader.equalsIgnoreCase("ADMIN") || roleHeader.equalsIgnoreCase("ROLE_ADMIN")
                        || roleHeader.equalsIgnoreCase("COURIER") || roleHeader.equalsIgnoreCase("ROLE_COURIER"));
                if (!isPrivileged && !authUserId.equals(customerId)) {
                    throw new ForbiddenException("Access denied: You cannot view notifications for another customer.");
                }
            } catch (NumberFormatException ignored) {}
        }
        return ResponseEntity.ok(notificationService.getNotificationsByCustomerId(customerId));
    }

    @GetMapping("/my-notifications")
    public ResponseEntity<List<NotificationResponse>> getMyNotifications(
            @RequestHeader(value = "X-User-Id", required = false) String userIdHeader
    ) {
        if (userIdHeader == null || userIdHeader.trim().isEmpty()) {
            throw new BadRequestException("Missing required X-User-Id header");
        }
        try {
            Long userId = Long.parseLong(userIdHeader.trim());
            return ResponseEntity.ok(notificationService.getNotificationsByCustomerId(userId));
        } catch (NumberFormatException e) {
            throw new BadRequestException("Invalid X-User-Id format");
        }
    }
}
