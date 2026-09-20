package com.traceit.tracking_service.dto;

import com.traceit.tracking_service.domain.Tracking;
import com.traceit.tracking_service.domain.TrackingHistory;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public class TrackingResponse {
    private Long id;
    private Long shipmentId;
    private String trackingNumber;
    private Long customerId;
    private BigDecimal currentLatitude;
    private BigDecimal currentLongitude;
    private String currentStatus;
    private String currentCheckpoint;
    private LocalDateTime lastUpdatedAt;
    private List<TrackingHistory> history;

    public TrackingResponse() {}

    public TrackingResponse(Tracking tracking, List<TrackingHistory> history) {
        this.id = tracking.getId();
        this.shipmentId = tracking.getShipmentId();
        this.trackingNumber = tracking.getTrackingNumber();
        this.customerId = tracking.getCustomerId();
        this.currentLatitude = tracking.getCurrentLatitude();
        this.currentLongitude = tracking.getCurrentLongitude();
        this.currentStatus = tracking.getCurrentStatus();
        this.currentCheckpoint = tracking.getCurrentCheckpoint();
        this.lastUpdatedAt = tracking.getLastUpdatedAt();
        this.history = history;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getShipmentId() { return shipmentId; }
    public void setShipmentId(Long shipmentId) { this.shipmentId = shipmentId; }

    public String getTrackingNumber() { return trackingNumber; }
    public void setTrackingNumber(String trackingNumber) { this.trackingNumber = trackingNumber; }

    public Long getCustomerId() { return customerId; }
    public void setCustomerId(Long customerId) { this.customerId = customerId; }

    public BigDecimal getCurrentLatitude() { return currentLatitude; }
    public void setCurrentLatitude(BigDecimal currentLatitude) { this.currentLatitude = currentLatitude; }

    public BigDecimal getCurrentLongitude() { return currentLongitude; }
    public void setCurrentLongitude(BigDecimal currentLongitude) { this.currentLongitude = currentLongitude; }

    public String getCurrentStatus() { return currentStatus; }
    public void setCurrentStatus(String currentStatus) { this.currentStatus = currentStatus; }

    public String getCurrentCheckpoint() { return currentCheckpoint; }
    public void setCurrentCheckpoint(String currentCheckpoint) { this.currentCheckpoint = currentCheckpoint; }

    public LocalDateTime getLastUpdatedAt() { return lastUpdatedAt; }
    public void setLastUpdatedAt(LocalDateTime lastUpdatedAt) { this.lastUpdatedAt = lastUpdatedAt; }

    public List<TrackingHistory> getHistory() { return history; }
    public void setHistory(List<TrackingHistory> history) { this.history = history; }
}
