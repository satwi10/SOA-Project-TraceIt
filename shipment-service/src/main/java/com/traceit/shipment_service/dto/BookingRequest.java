package com.traceit.shipment_service.dto;

public class BookingRequest {
    private Long customerId;
    private String pickupAddress;
    private String deliveryAddress;
    private String packageDetails;

    public BookingRequest() {}

    public BookingRequest(Long customerId, String pickupAddress, String deliveryAddress, String packageDetails) {
        this.customerId = customerId;
        this.pickupAddress = pickupAddress;
        this.deliveryAddress = deliveryAddress;
        this.packageDetails = packageDetails;
    }

    public Long getCustomerId() { return customerId; }
    public void setCustomerId(Long customerId) { this.customerId = customerId; }

    public String getPickupAddress() { return pickupAddress; }
    public void setPickupAddress(String pickupAddress) { this.pickupAddress = pickupAddress; }

    public String getDeliveryAddress() { return deliveryAddress; }
    public void setDeliveryAddress(String deliveryAddress) { this.deliveryAddress = deliveryAddress; }

    public String getPackageDetails() { return packageDetails; }
    public void setPackageDetails(String packageDetails) { this.packageDetails = packageDetails; }
}
