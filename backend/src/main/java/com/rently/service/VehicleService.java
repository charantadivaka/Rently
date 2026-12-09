package com.rently.service;

import com.rently.dto.vehicle.AvailabilityDto;
import com.rently.dto.vehicle.VehicleResponse;
import com.rently.exception.BusinessException;
import com.rently.exception.ForbiddenException;
import com.rently.exception.ResourceNotFoundException;
import com.rently.model.Vehicle;
import com.rently.model.VehicleMedia;
import com.rently.model.User;
import com.rently.model.VehicleAvailability;
import com.rently.model.enums.BookingStatus;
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
        return vehicleRepository.findNearbyVehicles(lat, lng, radius).stream().map(VehicleResponse::fromEntity).toList();
    }

    @Transactional(readOnly = true)
    public VehicleResponse getById(Long id) {
        Vehicle vehicle = vehicleRepository.findById(id)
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
        return vehicleRepository.findByOwnerId(owner.getId()).stream().map(VehicleResponse::fromEntity).toList();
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

        if (!vehicle.getOwner().getId().equals(owner.getId())) {
            throw new ForbiddenException("Only the owner can block availability");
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
}
