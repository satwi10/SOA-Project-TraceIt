package com.traceit.notification_service.dto;

public class NotificationRequest {
    private Long shipmentId;
    private Long customerId;
    private String status;
    private String checkpointName;
    private String message;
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
