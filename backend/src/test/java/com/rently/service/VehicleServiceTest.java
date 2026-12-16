package com.rently.service;

import com.rently.dto.vehicle.UpdateVehicleRequest;
import com.rently.dto.vehicle.VehicleResponse;
import com.rently.exception.BusinessException;
import com.rently.exception.ForbiddenException;
import com.rently.model.Booking;
import com.rently.model.User;
import com.rently.model.Vehicle;
import com.rently.model.enums.UserRole;
import com.rently.model.enums.VehicleType;
import com.rently.repository.BookingRepository;
import com.rently.repository.UserRepository;
import com.rently.repository.VehicleAvailabilityRepository;
import com.rently.repository.VehicleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class VehicleServiceTest {

    @Mock private VehicleRepository vehicleRepository;
    @Mock private UserRepository userRepository;
    @Mock private VehicleAvailabilityRepository availabilityRepository;
    @Mock private BookingRepository bookingRepository;
    @Mock private FileStorageService fileStorageService;

    @InjectMocks
    private VehicleService vehicleService;

    private User owner;
    private User otherOwner;
    private Vehicle vehicle;

    @BeforeEach
    void setUp() {
        owner = User.builder().id(1L).name("Owner").email("owner@test.com").role(UserRole.OWNER).build();
        otherOwner = User.builder().id(2L).name("Other").email("other@test.com").role(UserRole.OWNER).build();
        vehicle = Vehicle.builder()
                .id(10L)
                .owner(owner)
                .vehicleType(VehicleType.BIKE)
                .brand("Yamaha")
                .model("R15")
                .year(2023)
                .basePricePerHour(new BigDecimal("100.00"))
                .securityDeposit(new BigDecimal("500.00"))
                .available(true)
                .mediaList(new ArrayList<>())
                .build();
    }

    @Test
    void updateVehicleShouldRejectNonOwner() {
        UpdateVehicleRequest req = new UpdateVehicleRequest();
        req.setBasePricePerHour(new BigDecimal("150.00"));

        when(vehicleRepository.findWithDetailsByIdAndDeletedFalse(10L)).thenReturn(Optional.of(vehicle));
        when(userRepository.findByEmail("other@test.com")).thenReturn(Optional.of(otherOwner));

        assertThrows(ForbiddenException.class, () -> vehicleService.updateVehicle(10L, req, "other@test.com"));
    }

    @Test
    void toggleAvailabilityShouldUpdateFlagForOwner() {
        when(vehicleRepository.findWithDetailsByIdAndDeletedFalse(10L)).thenReturn(Optional.of(vehicle));
        when(userRepository.findByEmail("owner@test.com")).thenReturn(Optional.of(owner));
        when(vehicleRepository.save(any(Vehicle.class))).thenAnswer(inv -> inv.getArgument(0));

        VehicleResponse resp = vehicleService.toggleAvailability(10L, false, "owner@test.com");

        assertFalse(resp.isAvailable());
    }

    @Test
    void deleteVehicleShouldFailWhenOpenBookingsExist() {
        when(vehicleRepository.findWithDetailsByIdAndDeletedFalse(10L)).thenReturn(Optional.of(vehicle));
        when(userRepository.findByEmail("owner@test.com")).thenReturn(Optional.of(owner));
        when(bookingRepository.findByVehicleIdAndStatusIn(eq(10L), anyList()))
                .thenReturn(List.of(Booking.builder().id(99L).build()));

        assertThrows(BusinessException.class, () -> vehicleService.deleteVehicle(10L, "owner@test.com"));
        verify(vehicleRepository, never()).save(any());
        verify(vehicleRepository, never()).delete(any());
    }

    @Test
    void deleteVehicleShouldSoftDeleteAndPreserveMedia() {
        when(vehicleRepository.findWithDetailsByIdAndDeletedFalse(10L)).thenReturn(Optional.of(vehicle));
        when(userRepository.findByEmail("owner@test.com")).thenReturn(Optional.of(owner));
        when(bookingRepository.findByVehicleIdAndStatusIn(eq(10L), anyList())).thenReturn(List.of());
        when(vehicleRepository.save(any(Vehicle.class))).thenAnswer(inv -> inv.getArgument(0));

        vehicleService.deleteVehicle(10L, "owner@test.com");

        assertTrue(vehicle.isDeleted());
        assertFalse(vehicle.isAvailable());
        verify(vehicleRepository).save(vehicle);
        verify(vehicleRepository, never()).delete(any());
        verify(fileStorageService, never()).deleteDirectory(anyString());
    }

    @Test
    void nearbyShouldClampRadiusBounds() {
        when(vehicleRepository.findNearbyVehicles(
                eq(12.97), eq(77.59), eq(500.0), anyDouble(), anyDouble(), anyDouble(), anyDouble()))
                .thenReturn(List.of(vehicle));

        List<VehicleResponse> result = vehicleService.nearby(12.97, 77.59, 9999.0);

        assertEquals(1, result.size());
        verify(vehicleRepository).findNearbyVehicles(
                eq(12.97), eq(77.59), eq(500.0), anyDouble(), anyDouble(), anyDouble(), anyDouble());
    }

    @Test
    void blockAvailabilityShouldAllowAdmin() {
        User admin = User.builder().id(99L).name("Admin").email("admin@test.com").role(UserRole.ADMIN).build();
        java.time.LocalDateTime from = java.time.LocalDateTime.now().plusDays(1);
        java.time.LocalDateTime to = from.plusHours(4);

        when(vehicleRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(vehicle));
        when(userRepository.findByEmail("admin@test.com")).thenReturn(Optional.of(admin));
        when(bookingRepository.existsConflictingBooking(eq(10L), eq(from), eq(to), anyList())).thenReturn(false);
        when(availabilityRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        var dto = vehicleService.blockAvailability(10L, from, to, "Admin hold", "admin@test.com");

        assertTrue(dto.isBlocked());
        assertEquals("Admin hold", dto.getBlockReason());
    }
}
