package com.traceit.tracking_service.client;

import com.traceit.tracking_service.dto.VerifyOtpRequest;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(name = "SHIPMENT-SERVICE")
public interface ShipmentClient {

    @PostMapping("/api/shipments/internal/{trackingNumber}/verify-otp")
    ResponseEntity<Void> verifyDeliveryOtp(
            @PathVariable("trackingNumber") String trackingNumber,
            @RequestBody VerifyOtpRequest request
    );
}
