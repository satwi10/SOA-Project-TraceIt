package com.traceit.shipment_service.dto;

import com.traceit.shipment_service.domain.Shipment;
import java.time.LocalDateTime;

public class ShipmentResponse {
    private Long id;
    private String trackingNumber;
    private Long customerId;
    private String pickupAddress;
    private String deliveryAddress;
    private String packageDetails;
    private String status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public ShipmentResponse() {}

    public ShipmentResponse(Shipment shipment) {
        this.id = shipment.getId();
        this.trackingNumber = shipment.getTrackingNumber();
        this.customerId = shipment.getCustomerId();
        this.pickupAddress = shipment.getPickupAddress();
        this.deliveryAddress = shipment.getDeliveryAddress();
        this.packageDetails = shipment.getPackageDetails();
        this.status = shipment.getStatus();
        this.createdAt = shipment.getCreatedAt();
        this.updatedAt = shipment.getUpdatedAt();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getTrackingNumber() { return trackingNumber; }
    public void setTrackingNumber(String trackingNumber) { this.trackingNumber = trackingNumber; }

    public Long getCustomerId() { return customerId; }
    public void setCustomerId(Long customerId) { this.customerId = customerId; }

    public String getPickupAddress() { return pickupAddress; }
    public void setPickupAddress(String pickupAddress) { this.pickupAddress = pickupAddress; }

    public String getDeliveryAddress() { return deliveryAddress; }
    public void setDeliveryAddress(String deliveryAddress) { this.deliveryAddress = deliveryAddress; }

    public String getPackageDetails() { return packageDetails; }
    public void setPackageDetails(String packageDetails) { this.packageDetails = packageDetails; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
