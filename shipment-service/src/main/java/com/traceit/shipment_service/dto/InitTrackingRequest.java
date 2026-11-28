package com.traceit.shipment_service.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public class InitTrackingRequest {
    @NotNull(message = "Shipment ID is required")
    private Long shipmentId;

    @NotBlank(message = "Tracking number is required")
    private String trackingNumber;

    private Long customerId;
    private String initialLocation;

    public InitTrackingRequest() {}

    public InitTrackingRequest(Long shipmentId, String trackingNumber, Long customerId, String initialLocation) {
        this.shipmentId = shipmentId;
        this.trackingNumber = trackingNumber;
        this.customerId = customerId;
        this.initialLocation = initialLocation;
    }

    public Long getShipmentId() { return shipmentId; }
    public void setShipmentId(Long shipmentId) { this.shipmentId = shipmentId; }

    public String getTrackingNumber() { return trackingNumber; }
    public void setTrackingNumber(String trackingNumber) { this.trackingNumber = trackingNumber; }

    public Long getCustomerId() { return customerId; }
    public void setCustomerId(Long customerId) { this.customerId = customerId; }

    public String getInitialLocation() { return initialLocation; }
    public void setInitialLocation(String initialLocation) { this.initialLocation = initialLocation; }
}
