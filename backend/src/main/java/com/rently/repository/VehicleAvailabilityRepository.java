package com.rently.repository;

import com.rently.model.VehicleAvailability;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface VehicleAvailabilityRepository extends JpaRepository<VehicleAvailability, Long> {
    List<VehicleAvailability> findByVehicleId(Long vehicleId);

    @Query("SELECT COUNT(va) > 0 FROM VehicleAvailability va WHERE va.vehicle.id = :vehicleId " +
           "AND va.blocked = true AND va.availableFrom < :endTime AND va.availableTo > :startTime")
    boolean existsBlockedWindow(@Param("vehicleId") Long vehicleId,
                                @Param("startTime") LocalDateTime startTime,
                                @Param("endTime") LocalDateTime endTime);
}
