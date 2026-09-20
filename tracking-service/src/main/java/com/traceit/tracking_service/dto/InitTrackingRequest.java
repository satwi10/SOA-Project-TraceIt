package com.traceit.tracking_service.dto;

import java.math.BigDecimal;

public class InitTrackingRequest {
    private Long shipmentId;
    private String trackingNumber;
    private Long customerId;
    private String initialLocation;
    private BigDecimal latitude;
    private BigDecimal longitude;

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

    public BigDecimal getLatitude() { return latitude; }
    public void setLatitude(BigDecimal latitude) { this.latitude = latitude; }

    public BigDecimal getLongitude() { return longitude; }
    public void setLongitude(BigDecimal longitude) { this.longitude = longitude; }
}
