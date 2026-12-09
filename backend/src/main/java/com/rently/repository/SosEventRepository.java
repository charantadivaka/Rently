package com.rently.repository;

import com.rently.model.SosEvent;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SosEventRepository extends JpaRepository<SosEvent, Long> {
    Optional<SosEvent> findByBookingIdAndStatus(Long bookingId, String status);

    @EntityGraph(attributePaths = {"booking", "triggeredBy"})
    List<SosEvent> findByStatusOrderByCreatedAtDesc(String status);

    long countByStatus(String status);
}
