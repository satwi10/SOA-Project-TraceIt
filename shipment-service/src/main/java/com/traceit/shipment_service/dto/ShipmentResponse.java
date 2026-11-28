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
    private String deliveryOtp;
    private String podNotes;
    private LocalDateTime deliveredAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public ShipmentResponse() {}

    public ShipmentResponse(Shipment shipment) {
        this(shipment, true);
    }

    public ShipmentResponse(Shipment shipment, boolean includeOtp) {
        this.id = shipment.getId();
        this.trackingNumber = shipment.getTrackingNumber();
        this.customerId = shipment.getCustomerId();
        this.pickupAddress = shipment.getPickupAddress();
        this.deliveryAddress = shipment.getDeliveryAddress();
        this.packageDetails = shipment.getPackageDetails();
        this.status = shipment.getStatus();
        this.deliveryOtp = includeOtp ? shipment.getDeliveryOtp() : null;
        this.podNotes = shipment.getPodNotes();
        this.deliveredAt = shipment.getDeliveredAt();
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

    public String getDeliveryOtp() { return deliveryOtp; }
    public void setDeliveryOtp(String deliveryOtp) { this.deliveryOtp = deliveryOtp; }

    public String getPodNotes() { return podNotes; }
    public void setPodNotes(String podNotes) { this.podNotes = podNotes; }

    public LocalDateTime getDeliveredAt() { return deliveredAt; }
    public void setDeliveredAt(LocalDateTime deliveredAt) { this.deliveredAt = deliveredAt; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
