package com.traceit.tracking_service.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "tracking")
public class Tracking {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "shipment_id", nullable = false)
    private Long shipmentId;

    @Column(name = "tracking_number", unique = true, nullable = false)
    private String trackingNumber;

    @Column(name = "customer_id")
    private Long customerId;

    @Column(name = "current_latitude", precision = 10, scale = 6)
    private BigDecimal currentLatitude;

    @Column(name = "current_longitude", precision = 10, scale = 6)
    private BigDecimal currentLongitude;

    @Column(name = "current_status", nullable = false)
    private String currentStatus;

    @Column(name = "current_checkpoint")
    private String currentCheckpoint;

    @Column(name = "last_updated_at")
    private LocalDateTime lastUpdatedAt;

    public Tracking() {}

    public Tracking(Long shipmentId, String trackingNumber, Long customerId, BigDecimal currentLatitude, BigDecimal currentLongitude, String currentStatus, String currentCheckpoint) {
        this.shipmentId = shipmentId;
        this.trackingNumber = trackingNumber;
        this.customerId = customerId;
        this.currentLatitude = currentLatitude;
        this.currentLongitude = currentLongitude;
        this.currentStatus = currentStatus;
        this.currentCheckpoint = currentCheckpoint;
        this.lastUpdatedAt = LocalDateTime.now();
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
    public void setCurrentStatus(String currentStatus) {
        this.currentStatus = currentStatus;
        this.lastUpdatedAt = LocalDateTime.now();
    }

    public String getCurrentCheckpoint() { return currentCheckpoint; }
    public void setCurrentCheckpoint(String currentCheckpoint) { this.currentCheckpoint = currentCheckpoint; }

    public LocalDateTime getLastUpdatedAt() { return lastUpdatedAt; }
    public void setLastUpdatedAt(LocalDateTime lastUpdatedAt) { this.lastUpdatedAt = lastUpdatedAt; }
}
