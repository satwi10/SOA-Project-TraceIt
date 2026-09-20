package com.traceit.shipment_service.dto;

public class InitTrackingRequest {
    private Long shipmentId;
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
