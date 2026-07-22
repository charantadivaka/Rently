package com.rently.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "inspection_media")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class InspectionMedia {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "inspection_id", nullable = false)
    private Inspection inspection;

    @Column(nullable = false, length = 500)
    private String url;

    @Column(name = "media_type", length = 10)
    @Builder.Default private String mediaType = "IMAGE";

    @Column(name = "angle_tag", length = 50)
    private String angleTag;

    @Column(name = "damage_tag", length = 100)
    private String damageTag; // scratch, dent, broken_mirror, etc.

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
}
