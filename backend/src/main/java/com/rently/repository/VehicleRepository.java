package com.rently.repository;

import com.rently.model.Vehicle;
import com.rently.model.enums.VehicleType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;

@Repository
public interface VehicleRepository extends JpaRepository<Vehicle, Long> {
    List<Vehicle> findByOwnerId(Long ownerId);
    
    List<Vehicle> findByOwnerIdAndAvailableTrue(Long ownerId);

    Page<Vehicle> findByAvailableTrue(Pageable pageable);

    @Query("SELECT v FROM Vehicle v WHERE v.available = true " +
           "AND (:type IS NULL OR v.vehicleType = :type) " +
           "AND (:minPrice IS NULL OR v.basePricePerHour >= :minPrice) " +
           "AND (:maxPrice IS NULL OR v.basePricePerHour <= :maxPrice)")
    Page<Vehicle> searchVehicles(
            @Param("type") VehicleType type,
            @Param("minPrice") BigDecimal minPrice,
            @Param("maxPrice") BigDecimal maxPrice,
            Pageable pageable);

    @Query(value = "SELECT *, " +
           "(6371 * acos(cos(radians(:lat)) * cos(radians(location_lat)) * " +
           "cos(radians(location_lng) - radians(:lng)) + " +
           "sin(radians(:lat)) * sin(radians(location_lat)))) AS distance " +
           "FROM vehicles WHERE is_available = 1 HAVING distance < :radiusKm " +
           "ORDER BY distance", nativeQuery = true)
    List<Vehicle> findNearbyVehicles(@Param("lat") double lat,
                                     @Param("lng") double lng,
                                     @Param("radiusKm") double radiusKm);
}
