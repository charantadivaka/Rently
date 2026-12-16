package com.rently.service;

import com.rently.dto.vehicle.AvailabilityDto;
import com.rently.dto.vehicle.UpdateVehicleRequest;
import com.rently.dto.vehicle.VehicleResponse;
import com.rently.exception.BusinessException;
import com.rently.exception.ForbiddenException;
import com.rently.exception.ResourceNotFoundException;
import com.rently.model.Vehicle;
import com.rently.model.VehicleMedia;
import com.rently.model.User;
import com.rently.model.VehicleAvailability;
import com.rently.model.enums.BookingStatus;
import com.rently.model.enums.UserRole;
import com.rently.model.enums.VehicleType;
import com.rently.repository.BookingRepository;
import com.rently.repository.UserRepository;
import com.rently.repository.VehicleRepository;
import com.rently.repository.VehicleAvailabilityRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class VehicleService {

    private static final long MAX_VEHICLE_IMAGE_BYTES = 10L * 1024 * 1024;

    private final VehicleRepository vehicleRepository;
    private final UserRepository userRepository;
    private final VehicleAvailabilityRepository availabilityRepository;
    private final BookingRepository bookingRepository;
    private final FileStorageService fileStorageService;

    @Value("${app.upload.base-url:/api/uploads}")
    private String uploadBaseUrl;

    @Transactional(readOnly = true)
    public Page<VehicleResponse> search(String type, BigDecimal minPrice, BigDecimal maxPrice, Pageable pageable) {
        VehicleType vType = (type != null && !type.isBlank()) ? VehicleType.valueOf(type.toUpperCase()) : null;
        return vehicleRepository.searchVehicles(vType, minPrice, maxPrice, pageable).map(VehicleResponse::fromEntity);
    }

    @Transactional(readOnly = true)
    public List<VehicleResponse> nearby(double lat, double lng, double radius) {
        double safeRadius = Math.max(1.0, Math.min(radius, 500.0));
        double latDelta = safeRadius / 111.045;
        double cosLat = Math.max(Math.abs(Math.cos(Math.toRadians(lat))), 0.01);
        double lngDelta = Math.min(180.0, safeRadius / (111.045 * cosLat));

        double minLat = Math.max(-90.0, lat - latDelta);
        double maxLat = Math.min(90.0, lat + latDelta);
        double minLng = (lng - lngDelta < -180.0 || lng + lngDelta > 180.0) ? -180.0 : lng - lngDelta;
        double maxLng = (lng - lngDelta < -180.0 || lng + lngDelta > 180.0) ? 180.0 : lng + lngDelta;

        return vehicleRepository.findNearbyVehicles(lat, lng, safeRadius, minLat, maxLat, minLng, maxLng).stream()
                .map(VehicleResponse::fromEntity)
                .toList();
    }

    @Transactional(readOnly = true)
    public VehicleResponse getById(Long id) {
        Vehicle vehicle = vehicleRepository.findWithDetailsByIdAndDeletedFalse(id)
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle", id));
        return VehicleResponse.fromEntity(vehicle);
    }

    @Transactional
    public VehicleResponse createVehicle(
            String vehicleType, String brand, String model, int year, String color, String licensePlate,
            String fuelType, String transmission, int seatingCapacity, BigDecimal basePricePerHour,
            BigDecimal securityDeposit, String locationAddress, BigDecimal locationLat, BigDecimal locationLng,
            String description, int primaryIndex, List<MultipartFile> images, String ownerEmail) {

        if (images == null || images.size() < 3) {
            throw new BusinessException("Please upload at least 3 vehicle photos");
        }

        if (primaryIndex < 0 || primaryIndex >= images.size()) {
            throw new BusinessException("Primary image index is out of range");
        }

        int maxYear = LocalDateTime.now().getYear() + 1;
        if (year < 1980 || year > maxYear) {
            throw new BusinessException("Vehicle year must be between 1980 and " + maxYear);
        }

        if (seatingCapacity < 1 || seatingCapacity > 50) {
            throw new BusinessException("Seating capacity must be between 1 and 50");
        }

        if (basePricePerHour == null || basePricePerHour.compareTo(BigDecimal.ONE) < 0) {
            throw new BusinessException("Price per hour must be at least 1.00");
        }

        if (securityDeposit != null && securityDeposit.compareTo(BigDecimal.ZERO) < 0) {
            throw new BusinessException("Security deposit cannot be negative");
        }

        if (locationLat != null && (locationLat.compareTo(BigDecimal.valueOf(-90)) < 0
                || locationLat.compareTo(BigDecimal.valueOf(90)) > 0)) {
            throw new BusinessException("Latitude must be between -90 and 90");
        }

        if (locationLng != null && (locationLng.compareTo(BigDecimal.valueOf(-180)) < 0
                || locationLng.compareTo(BigDecimal.valueOf(180)) > 0)) {
            throw new BusinessException("Longitude must be between -180 and 180");
        }

        User owner = userRepository.findByEmail(ownerEmail)
                .orElseThrow(() -> new BusinessException("User not found"));

        Vehicle vehicle = Vehicle.builder()
                .owner(owner)
                .vehicleType(VehicleType.valueOf(vehicleType.toUpperCase()))
                .brand(brand.trim())
                .model(model.trim())
                .year(year)
                .color(color)
                .registrationNo(licensePlate.trim().toUpperCase())
                .basePricePerHour(basePricePerHour)
                .securityDeposit(securityDeposit)
                .locationAddress(locationAddress.trim())
                .locationLat(locationLat)
                .locationLng(locationLng)
                .fuelType(fuelType.toUpperCase())
                .transmission(transmission.toUpperCase())
                .seatingCapacity(seatingCapacity)
                .description(description)
                .available(true)
                .mediaList(new ArrayList<>())
                .build();

        Vehicle savedVehicle = vehicleRepository.save(vehicle);
        String relativeDir = "vehicles/" + savedVehicle.getId();

        try {
            String normalizedBaseUrl = uploadBaseUrl.endsWith("/")
                    ? uploadBaseUrl.substring(0, uploadBaseUrl.length() - 1)
                    : uploadBaseUrl;

            for (int i = 0; i < images.size(); i++) {
                MultipartFile image = images.get(i);
                String filename = fileStorageService.storeFile(
                        image, relativeDir, FileStorageService.IMAGE_TYPES, MAX_VEHICLE_IMAGE_BYTES, null);

                VehicleMedia media = VehicleMedia.builder()
                        .vehicle(savedVehicle)
                        .url(normalizedBaseUrl + "/vehicles/" + savedVehicle.getId() + "/" + filename)
                        .mediaType("IMAGE")
                        .primary(i == primaryIndex)
                        .build();
                savedVehicle.getMediaList().add(media);
            }

            return VehicleResponse.fromEntity(vehicleRepository.save(savedVehicle));
        } catch (Exception e) {
            fileStorageService.deleteDirectory(relativeDir);
            throw e;
        }
    }

    @Transactional(readOnly = true)
    public List<VehicleResponse> myVehicles(String ownerEmail) {
        User owner = userRepository.findByEmail(ownerEmail)
                .orElseThrow(() -> new BusinessException("User not found"));
        return vehicleRepository.findByOwnerIdAndDeletedFalse(owner.getId()).stream()
                .map(VehicleResponse::fromEntity)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<AvailabilityDto> getAvailability(Long vehicleId) {
        return availabilityRepository.findByVehicleId(vehicleId).stream()
                .map(AvailabilityDto::fromEntity)
                .toList();
    }

    @Transactional
    public AvailabilityDto blockAvailability(Long vehicleId, LocalDateTime from, LocalDateTime to, String reason, String ownerEmail) {
        if (from == null || to == null || !from.isBefore(to)) {
            throw new BusinessException("Block start time must be before end time");
        }

        Vehicle vehicle = vehicleRepository.findByIdForUpdate(vehicleId)
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle", vehicleId));

        User owner = userRepository.findByEmail(ownerEmail)
                .orElseThrow(() -> new BusinessException("User not found"));

        if (!vehicle.getOwner().getId().equals(owner.getId()) && owner.getRole() != UserRole.ADMIN) {
            throw new ForbiddenException("Only the owner or an admin can block availability");
        }

        if (bookingRepository.existsConflictingBooking(
                vehicleId, from, to, List.of(BookingStatus.PENDING, BookingStatus.CONFIRMED, BookingStatus.ACTIVE))) {
            throw new BusinessException("Cannot block availability during an existing booking");
        }

        VehicleAvailability availability = VehicleAvailability.builder()
                .vehicle(vehicle)
                .availableFrom(from)
                .availableTo(to)
                .blocked(true)
                .blockReason(reason)
                .build();

        return AvailabilityDto.fromEntity(availabilityRepository.save(availability));
    }

    @Transactional
    public VehicleResponse updateVehicle(Long vehicleId, UpdateVehicleRequest req, String ownerEmail) {
        Vehicle vehicle = getOwnedVehicle(vehicleId, ownerEmail);

        if (req.getBasePricePerHour() != null) vehicle.setBasePricePerHour(req.getBasePricePerHour());
        if (req.getSecurityDeposit() != null) vehicle.setSecurityDeposit(req.getSecurityDeposit());
        if (req.getLocationAddress() != null && !req.getLocationAddress().isBlank()) {
            vehicle.setLocationAddress(req.getLocationAddress().trim());
        }
        if (req.getLocationLat() != null) vehicle.setLocationLat(req.getLocationLat());
        if (req.getLocationLng() != null) vehicle.setLocationLng(req.getLocationLng());
        if (req.getDescription() != null) vehicle.setDescription(req.getDescription());
        if (req.getColor() != null) vehicle.setColor(req.getColor());
        if (req.getAvailable() != null) vehicle.setAvailable(req.getAvailable());

        return VehicleResponse.fromEntity(vehicleRepository.save(vehicle));
    }

    @Transactional
    public VehicleResponse toggleAvailability(Long vehicleId, boolean available, String ownerEmail) {
        Vehicle vehicle = getOwnedVehicle(vehicleId, ownerEmail);
        vehicle.setAvailable(available);
        return VehicleResponse.fromEntity(vehicleRepository.save(vehicle));
    }

    @Transactional
    public void deleteVehicle(Long vehicleId, String ownerEmail) {
        Vehicle vehicle = getOwnedVehicle(vehicleId, ownerEmail);
        boolean hasOpenBookings = !bookingRepository.findByVehicleIdAndStatusIn(
                vehicleId,
                List.of(BookingStatus.PENDING, BookingStatus.CONFIRMED, BookingStatus.ACTIVE, BookingStatus.DISPUTED)
        ).isEmpty();
        if (hasOpenBookings) {
            throw new BusinessException("Cannot delete a vehicle with pending, confirmed, active, or disputed bookings");
        }
        // Soft-delete so historical bookings, reviews, and media remain intact without FK violations
        vehicle.setDeleted(true);
        vehicle.setAvailable(false);
        vehicleRepository.save(vehicle);
    }

    private Vehicle getOwnedVehicle(Long vehicleId, String requesterEmail) {
        Vehicle vehicle = vehicleRepository.findWithDetailsByIdAndDeletedFalse(vehicleId)
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle", vehicleId));
        User user = userRepository.findByEmail(requesterEmail)
                .orElseThrow(() -> new BusinessException("User not found"));
        if (!vehicle.getOwner().getId().equals(user.getId()) && user.getRole() != UserRole.ADMIN) {
            throw new ForbiddenException("Not authorized to modify this vehicle");
        }
        return vehicle;
    }
}
