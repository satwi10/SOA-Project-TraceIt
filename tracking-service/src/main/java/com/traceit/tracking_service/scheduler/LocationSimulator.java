package com.traceit.tracking_service.scheduler;

import com.traceit.tracking_service.domain.Tracking;
import com.traceit.tracking_service.dto.LocationUpdateRequest;
import com.traceit.tracking_service.service.TrackingService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

@Component
@ConditionalOnProperty(name = "tracking.scheduler.enabled", havingValue = "true", matchIfMissing = false)
public class LocationSimulator {

    private static final Logger log = LoggerFactory.getLogger(LocationSimulator.class);

    private final TrackingService trackingService;

    public LocationSimulator(TrackingService trackingService) {
        this.trackingService = trackingService;
    }

    /**
     * Manual advancement logic if explicitly enabled via tracking.scheduler.enabled=true.
     * By default, automatic advancement is disabled so progression only occurs via manual courier telemetry updates.
     */
    public void simulateTelemetryUpdates() {
        List<Tracking> activeList = trackingService.getActiveShipments();
        if (activeList == null || activeList.isEmpty()) {
            return;
        }

        log.info("Checking {} active shipment(s) for checkpoint advancement...", activeList.size());

        for (Tracking item : activeList) {
            String currentCheckpoint = item.getCurrentCheckpoint();
            String currentStatus = item.getCurrentStatus();

            if ("DELIVERED".equalsIgnoreCase(currentStatus) || "Delivered".equalsIgnoreCase(currentCheckpoint)) {
                continue;
            }

            LocationUpdateRequest updateReq = new LocationUpdateRequest();

            if (currentCheckpoint == null || currentCheckpoint.equalsIgnoreCase("Booked") || "BOOKED".equalsIgnoreCase(currentStatus)) {
                updateReq.setStatus("IN_TRANSIT");
                updateReq.setLatitude(new BigDecimal("12.9716"));
                updateReq.setLongitude(new BigDecimal("77.5946"));
                updateReq.setCheckpointName("Origin Hub");
            } else if (currentCheckpoint.equalsIgnoreCase("Origin Hub")) {
                updateReq.setStatus("IN_TRANSIT");
                updateReq.setLatitude(new BigDecimal("13.0827"));
                updateReq.setLongitude(new BigDecimal("80.2707"));
                updateReq.setCheckpointName("In Transit");
            } else if (currentCheckpoint.equalsIgnoreCase("In Transit")) {
                updateReq.setStatus("IN_TRANSIT");
                updateReq.setLatitude(new BigDecimal("17.3850"));
                updateReq.setLongitude(new BigDecimal("78.4867"));
                updateReq.setCheckpointName("Regional Hub");
            } else if (currentCheckpoint.equalsIgnoreCase("Regional Hub")) {
                updateReq.setStatus("OUT_FOR_DELIVERY");
                updateReq.setLatitude(new BigDecimal("19.0760"));
                updateReq.setLongitude(new BigDecimal("72.8777"));
                updateReq.setCheckpointName("Out for Delivery");
            } else if (currentCheckpoint.equalsIgnoreCase("Out for Delivery")) {
                updateReq.setStatus("DELIVERED");
                updateReq.setLatitude(new BigDecimal("28.6139"));
                updateReq.setLongitude(new BigDecimal("77.2090"));
                updateReq.setCheckpointName("Delivered");
            } else {
                // Fallback for custom checkpoints: move towards DELIVERED
                updateReq.setStatus("DELIVERED");
                updateReq.setLatitude(item.getCurrentLatitude() != null ? item.getCurrentLatitude().add(new BigDecimal("0.01")) : new BigDecimal("28.6139"));
                updateReq.setLongitude(item.getCurrentLongitude() != null ? item.getCurrentLongitude().add(new BigDecimal("0.01")) : new BigDecimal("77.2090"));
                updateReq.setCheckpointName("Delivered");
            }

            try {
                // updateLocationAndStatus internally updates tracking, tracking_history, and invokes NOTIFICATION-SERVICE via Feign
                trackingService.updateLocationAndStatus(item.getTrackingNumber(), updateReq);
                log.info("Successfully advanced tracking [{}] -> Checkpoint: [{}], Status: [{}], Coords: [{}, {}]",
                        item.getTrackingNumber(), updateReq.getCheckpointName(), updateReq.getStatus(), updateReq.getLatitude(), updateReq.getLongitude());
            } catch (Exception e) {
                log.error("Failed to advance telemetry for tracking [{}]: {}", item.getTrackingNumber(), e.getMessage());
            }
        }
    }
}
