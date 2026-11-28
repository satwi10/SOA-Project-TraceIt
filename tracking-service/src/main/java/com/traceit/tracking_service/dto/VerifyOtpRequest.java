package com.traceit.tracking_service.dto;

public class VerifyOtpRequest {

    private String otp;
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
