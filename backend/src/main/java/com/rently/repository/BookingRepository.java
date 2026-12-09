package com.rently.repository;

import com.rently.model.Booking;
import com.rently.model.enums.BookingStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface BookingRepository extends JpaRepository<Booking, Long> {

    Optional<Booking> findByBookingCode(String bookingCode);

    Page<Booking> findByRenterIdOrderByCreatedAtDesc(Long renterId, Pageable pageable);
    Page<Booking> findByOwnerIdOrderByCreatedAtDesc(Long ownerId, Pageable pageable);
    List<Booking> findByOwnerId(Long ownerId);

    List<Booking> findByVehicleIdAndStatusIn(Long vehicleId, List<BookingStatus> statuses);

    @Query("SELECT COUNT(b) > 0 FROM Booking b WHERE b.vehicle.id = :vehicleId " +
           "AND b.status IN :statuses " +
           "AND b.startTime < :endTime AND b.endTime > :startTime")
    boolean existsConflictingBooking(@Param("vehicleId") Long vehicleId,
                                     @Param("startTime") LocalDateTime startTime,
                                     @Param("endTime") LocalDateTime endTime,
                                     @Param("statuses") List<BookingStatus> statuses);

    List<Booking> findByStatusAndStartTimeBefore(BookingStatus status, LocalDateTime time);

    @Query("SELECT b FROM Booking b WHERE b.status = :status AND b.renter.id = :userId")
    Optional<Booking> findActiveBookingByRenter(@Param("status") BookingStatus status, @Param("userId") Long userId);

    @Query("SELECT COUNT(b) > 0 FROM Booking b WHERE b.id = :bookingId AND (b.owner.email = :email OR b.renter.email = :email)")
    boolean isParticipant(@Param("bookingId") Long bookingId, @Param("email") String email);
}
