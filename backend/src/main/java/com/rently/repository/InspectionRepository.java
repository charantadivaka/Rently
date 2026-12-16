package com.rently.repository;

import com.rently.model.Inspection;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface InspectionRepository extends JpaRepository<Inspection, Long> {
    boolean existsByBookingIdAndInspectionType(Long bookingId, String type);

    boolean existsByBookingIdAndInspectionTypeAndSubmittedById(Long bookingId, String type, Long submittedById);

    @EntityGraph(attributePaths = {"submittedBy"})
    List<Inspection> findByBookingId(Long bookingId);
}
