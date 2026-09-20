package com.traceit.tracking_service.repository;

import com.traceit.tracking_service.domain.Tracking;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TrackingRepository extends JpaRepository<Tracking, Long> {
    Optional<Tracking> findByTrackingNumber(String trackingNumber);
    Optional<Tracking> findByShipmentId(Long shipmentId);
    List<Tracking> findByCurrentStatusNot(String status);
}
