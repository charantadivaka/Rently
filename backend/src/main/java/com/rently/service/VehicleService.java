package com.rently.service;

import com.rently.exception.BusinessException;
import com.rently.model.Vehicle;
import com.rently.model.VehicleMedia;
import com.rently.model.User;
import com.rently.model.VehicleAvailability;
import com.rently.model.enums.VehicleType;
import com.rently.repository.UserRepository;
import com.rently.repository.VehicleRepository;
import com.rently.repository.VehicleAvailabilityRepository;
import com.rently.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class VehicleService {

    private final VehicleRepository vehicleRepository;
    private final UserRepository userRepository;
    private final VehicleAvailabilityRepository availabilityRepository;

    @Value("${app.upload.base-url:/api/uploads}")
    private String uploadBaseUrl;

    private static final String VEHICLE_UPLOAD_DIR = "uploads/vehicles";

    public Page<Vehicle> search(String type, BigDecimal minPrice, BigDecimal maxPrice, Pageable pageable) {
        VehicleType vType = (type != null) ? VehicleType.valueOf(type.toUpperCase()) : null;
        return vehicleRepository.searchVehicles(vType, minPrice, maxPrice, pageable);
    }

    public List<Vehicle> nearby(double lat, double lng, double radius) {
        return vehicleRepository.findNearbyVehicles(lat, lng, radius);
    }

    public Vehicle getById(Long id) {
        return vehicleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle", id));
    }

    @Transactional
    public Vehicle createVehicle(
            String vehicleType, String brand, String model, int year, String color, String licensePlate,
            String fuelType, String transmission, int seatingCapacity, BigDecimal basePricePerHour,
            BigDecimal securityDeposit, String locationAddress, BigDecimal locationLat, BigDecimal locationLng,
            String description, int primaryIndex, List<MultipartFile> images, String ownerEmail) throws IOException {

        if (images == null || images.size() < 3) {
            throw new BusinessException("Please upload at least 3 vehicle photos");
        }
        
        for (MultipartFile image : images) {
            String contentType = image.getContentType();
            List<String> allowedTypes = Arrays.asList("image/jpeg", "image/png", "image/webp");
            if (contentType == null || !allowedTypes.contains(contentType)) {
                throw new BusinessException("Invalid image format. Only JPG, PNG, and WebP are allowed.");
            }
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

        Path uploadPath = Paths.get(VEHICLE_UPLOAD_DIR, savedVehicle.getId().toString());
        try {
            Files.createDirectories(uploadPath);

            String normalizedBaseUrl = uploadBaseUrl.endsWith("/")
                    ? uploadBaseUrl.substring(0, uploadBaseUrl.length() - 1)
                    : uploadBaseUrl;

            for (int i = 0; i < images.size(); i++) {
                MultipartFile image = images.get(i);
                String originalName = image.getOriginalFilename() != null ? image.getOriginalFilename() : "vehicle-image";
                String filename = UUID.randomUUID() + "_" + originalName.replaceAll("\\s+", "_");
                Path filePath = uploadPath.resolve(filename);
                image.transferTo(filePath.toFile());

                VehicleMedia media = VehicleMedia.builder()
                        .vehicle(savedVehicle)
                        .url(normalizedBaseUrl + "/vehicles/" + savedVehicle.getId() + "/" + filename)
                        .mediaType(image.getContentType() != null && image.getContentType().startsWith("video") ? "VIDEO" : "IMAGE")
                        .primary(i == primaryIndex)
                        .build();
                savedVehicle.getMediaList().add(media);
            }

            return vehicleRepository.save(savedVehicle);
        } catch (Exception e) {
            try {
                org.springframework.util.FileSystemUtils.deleteRecursively(uploadPath);
            } catch (IOException ignored) {}
            throw e;
        }
    }

    public List<Vehicle> myVehicles(String ownerEmail) {
        User owner = userRepository.findByEmail(ownerEmail)
                .orElseThrow(() -> new BusinessException("User not found"));
        return vehicleRepository.findByOwnerId(owner.getId());
    }

    public List<VehicleAvailability> getAvailability(Long vehicleId) {
        return availabilityRepository.findByVehicleId(vehicleId);
    }

    @Transactional
    public VehicleAvailability blockAvailability(Long vehicleId, LocalDateTime from, LocalDateTime to, String reason, String ownerEmail) {
        Vehicle vehicle = vehicleRepository.findById(vehicleId)
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle", vehicleId));
                
        User owner = userRepository.findByEmail(ownerEmail)
                .orElseThrow(() -> new BusinessException("User not found"));
                
        if (!vehicle.getOwner().getId().equals(owner.getId())) {
            throw new BusinessException("Only the owner can block availability");
        }
        
        VehicleAvailability availability = VehicleAvailability.builder()
                .vehicle(vehicle)
                .availableFrom(from)
                .availableTo(to)
                .blocked(true)
                .blockReason(reason)
                .build();
                
        return availabilityRepository.save(availability);
    }
}
