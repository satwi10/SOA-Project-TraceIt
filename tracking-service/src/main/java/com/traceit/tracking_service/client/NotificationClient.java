package com.traceit.tracking_service.client;

import com.traceit.tracking_service.dto.NotificationTriggerRequest;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(name = "NOTIFICATION-SERVICE", fallback = NotificationClientFallback.class)
public interface NotificationClient {

    @PostMapping("/api/notifications")
    ResponseEntity<?> sendNotification(@RequestBody NotificationTriggerRequest request);
}
