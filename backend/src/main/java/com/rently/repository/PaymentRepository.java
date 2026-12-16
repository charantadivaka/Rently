package com.rently.repository;

import com.rently.model.Payment;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface PaymentRepository extends JpaRepository<Payment, Long> {
    @EntityGraph(attributePaths = {"booking", "booking.renter", "booking.owner", "booking.vehicle"})
    Optional<Payment> findByGatewayOrderId(String gatewayOrderId);
    Optional<Payment> findByBookingIdAndPaymentTypeAndStatus(Long bookingId, String paymentType, String status);
}
