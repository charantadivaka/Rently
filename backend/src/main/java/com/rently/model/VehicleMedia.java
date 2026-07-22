package com.rently.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "vehicle_media")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class VehicleMedia {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "vehicle_id", nullable = false)
    private Vehicle vehicle;

    @Column(nullable = false, length = 500)
    private String url;

    @Column(name = "media_type", length = 10)
    @Builder.Default
    private String mediaType = "IMAGE";

    @Column(name = "angle_tag", length = 50)
    private String angleTag; // front, rear, left, right, interior, dashboard

    @Column(name = "is_primary")
    @Builder.Default
    private boolean primary = false;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
}
