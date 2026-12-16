package com.rently.repository;

import com.rently.model.Booking;
import com.rently.model.enums.BookingStatus;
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
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface BookingRepository extends JpaRepository<Booking, Long> {

    Optional<Booking> findByBookingCode(String bookingCode);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT b FROM Booking b WHERE b.id = :id")
    Optional<Booking> findByIdForUpdate(@Param("id") Long id);

    @EntityGraph(attributePaths = {"renter", "owner"})
    Optional<Booking> findWithParticipantsById(Long id);

    @EntityGraph(attributePaths = {"vehicle", "owner", "renter"})
    Page<Booking> findByRenterIdOrderByCreatedAtDesc(Long renterId, Pageable pageable);

    @EntityGraph(attributePaths = {"vehicle", "owner", "renter"})
    Page<Booking> findByOwnerIdOrderByCreatedAtDesc(Long ownerId, Pageable pageable);

    List<Booking> findByOwnerId(Long ownerId);

    long countByOwnerId(Long ownerId);

    @Query("SELECT COALESCE(SUM(b.ownerPayout), 0) FROM Booking b " +
           "WHERE b.owner.id = :ownerId AND b.status = com.rently.model.enums.BookingStatus.COMPLETED")
    BigDecimal sumCompletedOwnerPayoutByOwnerId(@Param("ownerId") Long ownerId);

    @Query("SELECT FUNCTION('DATE_FORMAT', b.endTime, '%Y-%m'), COALESCE(SUM(b.ownerPayout), 0) " +
           "FROM Booking b WHERE b.owner.id = :ownerId AND b.status = com.rently.model.enums.BookingStatus.COMPLETED " +
           "GROUP BY FUNCTION('DATE_FORMAT', b.endTime, '%Y-%m') " +
           "ORDER BY FUNCTION('DATE_FORMAT', b.endTime, '%Y-%m') ASC")
    List<Object[]> sumMonthlyCompletedPayoutByOwnerId(@Param("ownerId") Long ownerId);

    List<Booking> findByVehicleIdAndStatusIn(Long vehicleId, List<BookingStatus> statuses);

    long countByStatusIn(List<BookingStatus> statuses);

    @Query("SELECT COALESCE(SUM(b.platformFee), 0) FROM Booking b WHERE b.status IN :statuses")
    BigDecimal sumPlatformFeeByStatusIn(@Param("statuses") List<BookingStatus> statuses);

    @Query("SELECT COUNT(b) > 0 FROM Booking b WHERE b.vehicle.id = :vehicleId " +
           "AND b.status IN :statuses " +
           "AND b.startTime < :endTime AND b.endTime > :startTime")
    boolean existsConflictingBooking(@Param("vehicleId") Long vehicleId,
                                     @Param("startTime") LocalDateTime startTime,
                                     @Param("endTime") LocalDateTime endTime,
                                     @Param("statuses") List<BookingStatus> statuses);

    @Query("SELECT COUNT(b) > 0 FROM Booking b WHERE b.id = :bookingId AND (b.owner.email = :email OR b.renter.email = :email)")
    boolean isParticipant(@Param("bookingId") Long bookingId, @Param("email") String email);
}
