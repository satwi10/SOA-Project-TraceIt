package com.traceit.notification_service.dto;

import com.traceit.notification_service.domain.Notification;
import java.time.LocalDateTime;

public class NotificationResponse {
    private Long id;
    private Long shipmentId;
    private Long customerId;
    private String message;
    private String channel;
    private String status;
    private LocalDateTime createdAt;

    public NotificationResponse() {}

    public NotificationResponse(Notification notification) {
        this.id = notification.getId();
        this.shipmentId = notification.getShipmentId();
        this.customerId = notification.getCustomerId();
        this.message = notification.getMessage();
        this.channel = notification.getChannel();
        this.status = notification.getStatus();
        this.createdAt = notification.getCreatedAt();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getShipmentId() { return shipmentId; }
    public void setShipmentId(Long shipmentId) { this.shipmentId = shipmentId; }

    public Long getCustomerId() { return customerId; }
    public void setCustomerId(Long customerId) { this.customerId = customerId; }

    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }

    public String getChannel() { return channel; }
    public void setChannel(String channel) { this.channel = channel; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
