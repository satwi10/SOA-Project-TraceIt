package com.traceit.tracking_service.dto;

import java.math.BigDecimal;

public class LocationUpdateRequest {
    private BigDecimal latitude;
    private BigDecimal longitude;
    private String status;
    private String checkpointName;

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
}
