package com.rently.service;

import com.rently.dto.admin.AdminStatsResponse;
import com.rently.dto.admin.KycReviewRequest;
import com.rently.dto.dispute.DisputeResponse;
import com.rently.dto.kyc.KycDocumentDto;
import com.rently.dto.tracking.SosEventDto;
import com.rently.exception.BusinessException;
import com.rently.model.KycDocument;
import com.rently.model.User;
import com.rently.model.enums.BookingStatus;
import com.rently.model.enums.UserRole;
import com.rently.repository.BookingRepository;
import com.rently.repository.DisputeRepository;
import com.rently.repository.KycDocumentRepository;
import com.rently.repository.SosEventRepository;
import com.rently.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

/**
 * Provides platform-wide administrative telemetry, KYC moderation, dispute oversight, and SOS monitoring.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AdminService {

    private final UserRepository userRepository;
    private final BookingRepository bookingRepository;
    private final DisputeRepository disputeRepository;
    private final KycDocumentRepository kycDocumentRepository;
    private final SosEventRepository sosEventRepository;
    private final DisputeService disputeService;

    @Transactional(readOnly = true)
    public AdminStatsResponse getPlatformStats() {
        long totalUsers = userRepository.count();
        long totalOwners = userRepository.countByRoleIn(List.of(UserRole.OWNER, UserRole.BOTH));
        long totalRenters = userRepository.countByRoleIn(List.of(UserRole.RENTER, UserRole.BOTH));
        long totalBookings = bookingRepository.count();
        long activeBookings = bookingRepository.countByStatusIn(List.of(BookingStatus.CONFIRMED, BookingStatus.ACTIVE));
        BigDecimal totalRevenue = bookingRepository.sumPlatformFeeByStatusIn(
                List.of(BookingStatus.CONFIRMED, BookingStatus.ACTIVE, BookingStatus.COMPLETED));
        long activeSos = sosEventRepository.countByStatus("ACTIVE");
        long disputesOpen = disputeRepository.countByStatusIn(List.of("PENDING", "IN_REVIEW"));
        long pendingKyc = kycDocumentRepository.countByStatus("PENDING");

        return AdminStatsResponse.builder()
                .totalUsers(totalUsers)
                .totalOwners(totalOwners)
                .totalRenters(totalRenters)
                .totalBookings(totalBookings)
                .activeBookings(activeBookings)
                .totalRevenue(totalRevenue != null ? totalRevenue : BigDecimal.ZERO)
                .activeSos(activeSos)
                .disputesOpen(disputesOpen)
                .pendingKyc(pendingKyc)
                .build();
    }

    @Transactional(readOnly = true)
    public List<KycDocumentDto> getPendingKycDocuments() {
        return kycDocumentRepository.findByStatusOrderByCreatedAtDesc("PENDING").stream()
                .map(KycDocumentDto::fromEntity)
                .toList();
    }

    @Transactional
    public KycDocumentDto reviewKycDocument(Long kycId, KycReviewRequest request, String adminEmail) {
        KycDocument doc = kycDocumentRepository.findById(kycId)
                .orElseThrow(() -> new BusinessException("KYC document not found"));

        if (!"PENDING".equals(doc.getStatus())) {
            throw new BusinessException("KYC document has already been reviewed");
        }

        if (Boolean.TRUE.equals(request.getApproved())) {
            doc.setStatus("VERIFIED");
            doc.setRejectionReason(null);

            User user = doc.getUser();
            if ("AADHAAR".equalsIgnoreCase(doc.getDocType())) {
                user.setAadhaarVerified(true);
            } else if ("DRIVING_LICENSE".equalsIgnoreCase(doc.getDocType())) {
                user.setDlVerified(true);
            }
            userRepository.save(user);
            log.info("Admin {} approved KYC {} ({}) for user {}", adminEmail, kycId, doc.getDocType(), user.getId());
        } else {
            String reason = request.getRejectionReason();
            if (reason == null || reason.isBlank()) {
                throw new BusinessException("Rejection reason is required when rejecting KYC");
            }
            doc.setStatus("REJECTED");
            doc.setRejectionReason(reason.trim());
            log.info("Admin {} rejected KYC {} ({}) for user {}", adminEmail, kycId, doc.getDocType(), doc.getUser().getId());
        }

        return KycDocumentDto.fromEntity(kycDocumentRepository.save(doc));
    }

    @Transactional(readOnly = true)
    public List<DisputeResponse> getDisputes(String status) {
        return disputeService.getDisputesByStatus(status);
    }

    @Transactional(readOnly = true)
    public List<SosEventDto> getActiveSosEvents() {
        return sosEventRepository.findByStatusOrderByCreatedAtDesc("ACTIVE").stream()
                .map(SosEventDto::fromEntity)
                .toList();
    }
}
