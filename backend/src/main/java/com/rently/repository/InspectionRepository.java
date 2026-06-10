package com.rently.repository;

import com.rently.model.Inspection;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface InspectionRepository extends JpaRepository<Inspection, Long> {
    Optional<Inspection> findByBookingIdAndInspectionType(Long bookingId, String type);
    List<Inspection> findByBookingId(Long bookingId);
}
