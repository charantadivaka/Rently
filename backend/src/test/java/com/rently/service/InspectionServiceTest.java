package com.rently.service;

import com.rently.exception.BusinessException;
import com.rently.model.Booking;
import com.rently.model.Dispute;
import com.rently.model.Inspection;
import com.rently.model.User;
import com.rently.model.enums.BookingStatus;
import com.rently.model.enums.UserRole;
import com.rently.repository.BookingRepository;
import com.rently.repository.DisputeRepository;
import com.rently.repository.InspectionRepository;
import com.rently.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class InspectionServiceTest {

    @Mock private InspectionRepository inspectionRepository;
    @Mock private BookingRepository bookingRepository;
    @Mock private DisputeRepository disputeRepository;
    @Mock private UserRepository userRepository;
    @Mock private FileStorageService fileStorageService;

    @InjectMocks
    private InspectionService inspectionService;

    private User owner;
    private User renter;
    private Booking activeBooking;
    private MockMultipartFile photo;

    @BeforeEach
    void setUp() {
        owner = User.builder().id(1L).name("Owner").email("owner@test.com").role(UserRole.OWNER).build();
        renter = User.builder().id(2L).name("Renter").email("renter@test.com").role(UserRole.RENTER).build();
        activeBooking = Booking.builder()
                .id(10L)
                .bookingCode("RNT-INSP")
                .owner(owner)
                .renter(renter)
                .status(BookingStatus.ACTIVE)
                .build();
        photo = new MockMultipartFile("files", "photo.jpg", "image/jpeg", "img-bytes".getBytes());
    }

    @Test
    void testSubmitPostInspectionAllowsBothPartiesIndependently() {
        when(userRepository.findByEmail("renter@test.com")).thenReturn(Optional.of(renter));
        when(userRepository.findByEmail("owner@test.com")).thenReturn(Optional.of(owner));
        when(bookingRepository.findById(10L)).thenReturn(Optional.of(activeBooking));
        when(inspectionRepository.existsByBookingIdAndInspectionTypeAndSubmittedById(10L, "POST", 2L))
                .thenReturn(false);
        when(inspectionRepository.existsByBookingIdAndInspectionTypeAndSubmittedById(10L, "POST", 1L))
                .thenReturn(false);
        when(fileStorageService.storeFile(any(), eq("inspections/10"), eq(FileStorageService.INSPECTION_TYPES), anyLong(), isNull()))
                .thenReturn("stored.jpg");
        when(inspectionRepository.save(any(Inspection.class))).thenAnswer(inv -> inv.getArgument(0));

        Inspection renterPost = inspectionService.submitInspection(
                10L, "POST", "Renter clean return", false, List.of(photo), "renter@test.com");
        assertTrue(renterPost.isRenterSigned());
        assertFalse(renterPost.isOwnerSigned());

        Inspection ownerPost = inspectionService.submitInspection(
                10L, "POST", "Owner check", false, List.of(photo), "owner@test.com");
        assertTrue(ownerPost.isOwnerSigned());
        assertFalse(ownerPost.isRenterSigned());
    }

    @Test
    void testSubmitInspectionRejectsDuplicateFromSameParticipant() {
        when(userRepository.findByEmail("renter@test.com")).thenReturn(Optional.of(renter));
        when(bookingRepository.findById(10L)).thenReturn(Optional.of(activeBooking));
        when(inspectionRepository.existsByBookingIdAndInspectionTypeAndSubmittedById(10L, "POST", 2L))
                .thenReturn(true);

        BusinessException ex = assertThrows(BusinessException.class, () ->
                inspectionService.submitInspection(
                        10L, "POST", "Duplicate", false, List.of(photo), "renter@test.com"));

        assertTrue(ex.getMessage().contains("already submitted a POST inspection"));
        verify(inspectionRepository, never()).save(any(Inspection.class));
    }

    @Test
    void testPostDamageCreatesDamageDisputeEvenIfPriorNonDamageDisputeExists() {
        Dispute priorLateReturnDispute = Dispute.builder()
                .id(50L)
                .booking(activeBooking)
                .type("LATE_RETURN")
                .status("PENDING")
                .build();

        when(userRepository.findByEmail("owner@test.com")).thenReturn(Optional.of(owner));
        when(bookingRepository.findById(10L)).thenReturn(Optional.of(activeBooking));
        when(inspectionRepository.existsByBookingIdAndInspectionTypeAndSubmittedById(10L, "POST", 1L))
                .thenReturn(false);
        when(fileStorageService.storeFile(any(), eq("inspections/10"), eq(FileStorageService.INSPECTION_TYPES), anyLong(), isNull()))
                .thenReturn("damage.jpg");
        when(inspectionRepository.save(any(Inspection.class))).thenAnswer(inv -> inv.getArgument(0));
        when(disputeRepository.findByBookingId(10L)).thenReturn(List.of(priorLateReturnDispute));

        inspectionService.submitInspection(
                10L, "POST", "Scratched bumper", true, List.of(photo), "owner@test.com");

        assertEquals(BookingStatus.DISPUTED, activeBooking.getStatus());
        verify(disputeRepository, times(1)).save(argThat(d ->
                "DAMAGE".equals(d.getType()) && "PENDING".equals(d.getStatus())
                        && d.getAgainstUser().getId().equals(renter.getId())));
    }
}
