package com.rently.service;

import com.rently.dto.admin.AdminStatsResponse;
import com.rently.dto.admin.KycReviewRequest;
import com.rently.dto.kyc.KycDocumentDto;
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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdminServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private BookingRepository bookingRepository;
    @Mock private DisputeRepository disputeRepository;
    @Mock private KycDocumentRepository kycDocumentRepository;
    @Mock private SosEventRepository sosEventRepository;
    @Mock private DisputeService disputeService;

    @InjectMocks
    private AdminService adminService;

    @Test
    void getPlatformStatsReturnsAggregatedMetrics() {
        when(userRepository.count()).thenReturn(25L);
        when(userRepository.countByRoleIn(List.of(UserRole.OWNER, UserRole.BOTH))).thenReturn(10L);
        when(userRepository.countByRoleIn(List.of(UserRole.RENTER, UserRole.BOTH))).thenReturn(18L);
        when(bookingRepository.count()).thenReturn(40L);
        when(bookingRepository.countByStatusIn(List.of(BookingStatus.CONFIRMED, BookingStatus.ACTIVE))).thenReturn(6L);
        when(bookingRepository.sumPlatformFeeByStatusIn(
                List.of(BookingStatus.CONFIRMED, BookingStatus.ACTIVE, BookingStatus.COMPLETED)))
                .thenReturn(new BigDecimal("12500.00"));
        when(sosEventRepository.countByStatus("ACTIVE")).thenReturn(1L);
        when(disputeRepository.countByStatusIn(List.of("PENDING", "IN_REVIEW"))).thenReturn(3L);
        when(kycDocumentRepository.countByStatus("PENDING")).thenReturn(4L);

        AdminStatsResponse stats = adminService.getPlatformStats();

        assertEquals(25L, stats.getTotalUsers());
        assertEquals(10L, stats.getTotalOwners());
        assertEquals(18L, stats.getTotalRenters());
        assertEquals(40L, stats.getTotalBookings());
        assertEquals(6L, stats.getActiveBookings());
        assertEquals(new BigDecimal("12500.00"), stats.getTotalRevenue());
        assertEquals(1L, stats.getActiveSos());
        assertEquals(3L, stats.getDisputesOpen());
        assertEquals(4L, stats.getPendingKyc());
    }

    @Test
    void reviewKycApprovingAadhaarUpdatesUserFlag() {
        User user = User.builder().id(7L).name("Riya").email("riya@test.com").aadhaarVerified(false).build();
        KycDocument doc = KycDocument.builder()
                .id(12L)
                .user(user)
                .docType("AADHAAR")
                .docUrl("/api/v1/kyc/files/7/a.jpg")
                .status("PENDING")
                .build();

        when(kycDocumentRepository.findById(12L)).thenReturn(Optional.of(doc));
        when(kycDocumentRepository.save(any(KycDocument.class))).thenAnswer(inv -> inv.getArgument(0));

        KycReviewRequest req = KycReviewRequest.builder().approved(true).build();
        KycDocumentDto result = adminService.reviewKycDocument(12L, req, "admin@rently.com");

        assertEquals("VERIFIED", result.getStatus());
        assertTrue(user.isAadhaarVerified());
        verify(userRepository).save(user);
    }

    @Test
    void reviewKycRejectingWithoutReasonThrows() {
        User user = User.builder().id(8L).name("Aman").email("aman@test.com").build();
        KycDocument doc = KycDocument.builder()
                .id(15L)
                .user(user)
                .docType("DRIVING_LICENSE")
                .docUrl("/api/v1/kyc/files/8/dl.jpg")
                .status("PENDING")
                .build();

        when(kycDocumentRepository.findById(15L)).thenReturn(Optional.of(doc));

        KycReviewRequest req = KycReviewRequest.builder().approved(false).rejectionReason("   ").build();
        assertThrows(BusinessException.class, () -> adminService.reviewKycDocument(15L, req, "admin@rently.com"));
        verify(kycDocumentRepository, never()).save(any());
    }

    @Test
    void reviewKycAlreadyReviewedThrows() {
        User user = User.builder().id(9L).name("Karan").email("karan@test.com").build();
        KycDocument doc = KycDocument.builder()
                .id(18L)
                .user(user)
                .docType("AADHAAR")
                .docUrl("/api/v1/kyc/files/9/a.jpg")
                .status("VERIFIED")
                .build();

        when(kycDocumentRepository.findById(18L)).thenReturn(Optional.of(doc));

        KycReviewRequest req = KycReviewRequest.builder().approved(true).build();
        assertThrows(BusinessException.class, () -> adminService.reviewKycDocument(18L, req, "admin@rently.com"));
    }
}
