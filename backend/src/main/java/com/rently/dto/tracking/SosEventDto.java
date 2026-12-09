package com.rently.dto.tracking;

import com.rently.model.SosEvent;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
public class SosEventDto {
    private Long id;
    private Long bookingId;
    private BigDecimal lat;
    private BigDecimal lng;
    private String address;
    private String description;
    private String status;
    private boolean emergencyContactNotified;
    private String triggeredBy;
    private LocalDateTime createdAt;

    public static SosEventDto fromEntity(SosEvent sos) {
        return SosEventDto.builder()
                .id(sos.getId())
                .bookingId(sos.getBooking().getId())
                .lat(sos.getLat())
                .lng(sos.getLng())
                .address(sos.getAddress())
                .description(sos.getDescription())
                .status(sos.getStatus())
                .emergencyContactNotified(sos.isEmergencyContactNotified())
                .triggeredBy(sos.getTriggeredBy().getName())
                .createdAt(sos.getCreatedAt())
                .build();
    }
}
