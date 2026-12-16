package com.rently.repository;

import com.rently.model.Vehicle;
import com.rently.model.enums.VehicleType;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Repository
public interface VehicleRepository extends JpaRepository<Vehicle, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT v FROM Vehicle v WHERE v.id = :id AND v.deleted = false")
    Optional<Vehicle> findByIdForUpdate(@Param("id") Long id);

    @EntityGraph(attributePaths = {"owner", "mediaList"})
    Optional<Vehicle> findWithDetailsByIdAndDeletedFalse(Long id);

    @EntityGraph(attributePaths = {"owner", "mediaList"})
    List<Vehicle> findByOwnerIdAndDeletedFalse(Long ownerId);

    @EntityGraph(attributePaths = {"owner", "mediaList"})
    List<Vehicle> findByOwnerId(Long ownerId);

    long countByOwnerIdAndDeletedFalse(Long ownerId);

    List<Vehicle> findByOwnerIdAndAvailableTrueAndDeletedFalse(Long ownerId);

    @EntityGraph(attributePaths = {"owner"})
    Page<Vehicle> findByAvailableTrueAndDeletedFalse(Pageable pageable);

    @EntityGraph(attributePaths = {"owner"})
    @Query("SELECT v FROM Vehicle v WHERE v.deleted = false AND v.available = true " +
           "AND (:type IS NULL OR v.vehicleType = :type) " +
           "AND (:minPrice IS NULL OR v.basePricePerHour >= :minPrice) " +
           "AND (:maxPrice IS NULL OR v.basePricePerHour <= :maxPrice)")
    Page<Vehicle> searchVehicles(
            @Param("type") VehicleType type,
            @Param("minPrice") BigDecimal minPrice,
            @Param("maxPrice") BigDecimal maxPrice,
            Pageable pageable);

    @Query(value = "SELECT *, " +
           "(6371 * acos(LEAST(1.0, GREATEST(-1.0, " +
           "cos(radians(:lat)) * cos(radians(location_lat)) * " +
           "cos(radians(location_lng) - radians(:lng)) + " +
           "sin(radians(:lat)) * sin(radians(location_lat)))))) AS distance " +
           "FROM vehicles " +
           "WHERE is_deleted = 0 AND is_available = 1 " +
           "AND location_lat IS NOT NULL AND location_lng IS NOT NULL " +
           "AND location_lat BETWEEN :minLat AND :maxLat " +
           "AND location_lng BETWEEN :minLng AND :maxLng " +
           "HAVING distance < :radiusKm " +
           "ORDER BY distance " +
           "LIMIT 50", nativeQuery = true)
    List<Vehicle> findNearbyVehicles(@Param("lat") double lat,
                                     @Param("lng") double lng,
                                     @Param("radiusKm") double radiusKm,
                                     @Param("minLat") double minLat,
                                     @Param("maxLat") double maxLat,
                                     @Param("minLng") double minLng,
                                     @Param("maxLng") double maxLng);
}
