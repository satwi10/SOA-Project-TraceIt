package com.traceit.shipment_service.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class VerifyOtpRequest {

    @NotBlank(message = "Delivery OTP is required")
    private String otp;

    @Size(max = 500, message = "POD notes cannot exceed 500 characters")
    private String podNotes;

    public VerifyOtpRequest() {}

    public VerifyOtpRequest(String otp, String podNotes) {
        this.otp = otp;
        this.podNotes = podNotes;
    }

    public String getOtp() { return otp; }
    public void setOtp(String otp) { this.otp = otp; }

    public String getPodNotes() { return podNotes; }
    public void setPodNotes(String podNotes) { this.podNotes = podNotes; }
}
