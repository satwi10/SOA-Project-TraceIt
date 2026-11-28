package com.traceit.notification_service.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public class NotificationRequest {
    @NotNull(message = "Shipment ID is required")
    private Long shipmentId;

    @NotNull(message = "Customer ID is required")
    private Long customerId;

    @NotBlank(message = "Status is required")
    @Pattern(regexp = "^(?i)(BOOKED|IN_TRANSIT|OUT_FOR_DELIVERY|DELIVERED)?$", message = "Status must be one of: BOOKED, IN_TRANSIT, OUT_FOR_DELIVERY, DELIVERED")
    private String status;

    @Size(max = 255, message = "Checkpoint name cannot exceed 255 characters")
    private String checkpointName;

    private String message;

    @Pattern(regexp = "^(?i)(EMAIL|SMS|PUSH)?$", message = "Channel must be EMAIL, SMS, or PUSH")
    private String channel; // EMAIL, SMS, PUSH

    public NotificationRequest() {}

    public NotificationRequest(Long shipmentId, Long customerId, String status, String checkpointName, String message, String channel) {
        this.shipmentId = shipmentId;
        this.customerId = customerId;
        this.status = status;
        this.checkpointName = checkpointName;
        this.message = message;
        this.channel = channel;
    }

    public Long getShipmentId() { return shipmentId; }
    public void setShipmentId(Long shipmentId) { this.shipmentId = shipmentId; }

    public Long getCustomerId() { return customerId; }
    public void setCustomerId(Long customerId) { this.customerId = customerId; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getCheckpointName() { return checkpointName; }
    public void setCheckpointName(String checkpointName) { this.checkpointName = checkpointName; }

    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }

    public String getChannel() { return channel; }
    public void setChannel(String channel) { this.channel = channel; }
}
