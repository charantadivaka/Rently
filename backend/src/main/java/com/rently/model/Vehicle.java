package com.rently.model;

import com.rently.model.enums.VehicleType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.BatchSize;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "vehicles")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Vehicle {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "owner_id", nullable = false)
    private User owner;

    @Enumerated(EnumType.STRING)
    @Column(name = "vehicle_type", nullable = false)
    private VehicleType vehicleType;

    @Column(nullable = false, length = 80)
    private String brand;

    @Column(nullable = false, length = 80)
    private String model;

    @Column(nullable = false)
    private int year;

    @Column(length = 50)
    private String color;

    @Column(name = "registration_no", nullable = false, unique = true, length = 30)
    private String registrationNo;

    @Column(name = "base_price_per_hour", nullable = false, precision = 10, scale = 2)
    private BigDecimal basePricePerHour;

    @Column(name = "security_deposit", precision = 10, scale = 2)
    @Builder.Default private BigDecimal securityDeposit = new BigDecimal("500.00");

    @Column(name = "location_address", length = 300)
    private String locationAddress;

    @Column(name = "location_lat", precision = 10, scale = 8)
    private BigDecimal locationLat;

    @Column(name = "location_lng", precision = 11, scale = 8)
    private BigDecimal locationLng;

    @Column(name = "fuel_type", length = 20)
    @Builder.Default private String fuelType = "PETROL";

    @Column(length = 20)
    @Builder.Default private String transmission = "MANUAL";

    @Column(name = "seating_capacity")
    @Builder.Default private int seatingCapacity = 2;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "is_available")
    @Builder.Default private boolean available = true;

    @Column(name = "is_deleted", nullable = false)
    @Builder.Default private boolean deleted = false;

    @Column(name = "insurance_valid_until")
    private LocalDate insuranceValidUntil;

    @Column(name = "avg_rating", precision = 3, scale = 2)
    @Builder.Default private BigDecimal avgRating = BigDecimal.ZERO;

    @Column(name = "total_trips")
    @Builder.Default private int totalTrips = 0;

    @OneToMany(mappedBy = "vehicle", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    @BatchSize(size = 25)
    @Builder.Default private List<VehicleMedia> mediaList = new ArrayList<>();

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}
