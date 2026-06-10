package com.rently.service;

import com.rently.dto.dispute.DisputeRequest;
import com.rently.exception.BusinessException;
import com.rently.model.Booking;
import com.rently.model.Dispute;
import com.rently.model.User;
import com.rently.repository.BookingRepository;
import com.rently.repository.DisputeRepository;
import com.rently.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class DisputeService {

    private final DisputeRepository disputeRepository;
    private final BookingRepository bookingRepository;
    private final UserRepository userRepository;

    @Transactional
    public void raiseDispute(DisputeRequest req, String userEmail) {
        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new BusinessException("User not found"));

        Booking booking = bookingRepository.findById(req.getBookingId())
                .orElseThrow(() -> new BusinessException("Booking not found"));

        if (!booking.getOwner().getId().equals(user.getId()) && !booking.getRenter().getId().equals(user.getId())) {
            throw new BusinessException("Only the owner or renter can raise a dispute for this booking");
        }

        Dispute dispute = Dispute.builder()
                .booking(booking)
                .raisedBy(user)
                .reason(req.getReason())
                .description(req.getDescription())
                .status("PENDING")
                .build();

        disputeRepository.save(dispute);
    }

    @Transactional
    public void resolveDispute(Long disputeId, String resolution, String adminEmail) {
        // Admin authorization is handled by Spring Security @PreAuthorize on controller
        Dispute dispute = disputeRepository.findById(disputeId)
                .orElseThrow(() -> new BusinessException("Dispute not found"));

        dispute.setStatus("RESOLVED");
        dispute.setAdminResolution(resolution);
        
        disputeRepository.save(dispute);
    }

    public List<Dispute> getAllPendingDisputes() {
        return disputeRepository.findByStatus("PENDING");
    }

    public List<Dispute> getMyDisputes(String userEmail) {
        User user = userRepository.findByEmail(userEmail).orElseThrow();
        return disputeRepository.findByRaisedById(user.getId());
    }
}
