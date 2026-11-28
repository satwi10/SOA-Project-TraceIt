package com.traceit.tracking_service.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public class LocationUpdateRequest {
    @DecimalMin(value = "-90.0", message = "Latitude must be between -90 and 90")
    @DecimalMax(value = "90.0", message = "Latitude must be between -90 and 90")
    private BigDecimal latitude;

    @DecimalMin(value = "-180.0", message = "Longitude must be between -180 and 180")
    @DecimalMax(value = "180.0", message = "Longitude must be between -180 and 180")
    private BigDecimal longitude;

    @Pattern(regexp = "^(?i)(BOOKED|IN_TRANSIT|OUT_FOR_DELIVERY|DELIVERED)?$", message = "Status must be one of: BOOKED, IN_TRANSIT, OUT_FOR_DELIVERY, DELIVERED")
    private String status;

    @Size(max = 255, message = "Checkpoint name cannot exceed 255 characters")
    private String checkpointName;

    private String deliveryOtp;

    @Size(max = 500, message = "POD notes cannot exceed 500 characters")
    private String podNotes;

    public LocationUpdateRequest() {}

    public LocationUpdateRequest(BigDecimal latitude, BigDecimal longitude, String status, String checkpointName) {
        this.latitude = latitude;
        this.longitude = longitude;
        this.status = status;
        this.checkpointName = checkpointName;
    }

    public BigDecimal getLatitude() { return latitude; }
    public void setLatitude(BigDecimal latitude) { this.latitude = latitude; }

    public BigDecimal getLongitude() { return longitude; }
    public void setLongitude(BigDecimal longitude) { this.longitude = longitude; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getCheckpointName() { return checkpointName; }
    public void setCheckpointName(String checkpointName) { this.checkpointName = checkpointName; }

    public String getDeliveryOtp() { return deliveryOtp; }
    public void setDeliveryOtp(String deliveryOtp) { this.deliveryOtp = deliveryOtp; }

    public String getPodNotes() { return podNotes; }
    public void setPodNotes(String podNotes) { this.podNotes = podNotes; }
}
