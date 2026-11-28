package com.traceit.tracking_service.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

public class InitTrackingRequest {
    @NotNull(message = "Shipment ID is required")
    private Long shipmentId;

    @NotBlank(message = "Tracking number is required")
    private String trackingNumber;

    private Long customerId;
    private String initialLocation;

    @DecimalMin(value = "-90.0", message = "Latitude must be between -90 and 90")
    @DecimalMax(value = "90.0", message = "Latitude must be between -90 and 90")
    private BigDecimal latitude;

    @DecimalMin(value = "-180.0", message = "Longitude must be between -180 and 180")
    @DecimalMax(value = "180.0", message = "Longitude must be between -180 and 180")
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
