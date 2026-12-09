package com.rently.dto.inspection;

import com.rently.model.Inspection;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
public class InspectionResponse {
    private Long id;
    private Long bookingId;
    private String inspectionType;
    private Long submittedById;
    private String submittedByName;
    private String notes;
    private boolean damageFound;
    private boolean ownerSigned;
    private boolean renterSigned;
    private LocalDateTime createdAt;
    private List<MediaDto> mediaList;

    @Data
    @Builder
    public static class MediaDto {
        private Long id;
        private String url;
        private String mediaType;
        private String angleTag;
        private String damageTag;
    }

    public static InspectionResponse fromEntity(Inspection inspection) {
        return InspectionResponse.builder()
                .id(inspection.getId())
                .bookingId(inspection.getBooking().getId())
                .inspectionType(inspection.getInspectionType())
                .submittedById(inspection.getSubmittedBy().getId())
                .submittedByName(inspection.getSubmittedBy().getName())
                .notes(inspection.getNotes())
                .damageFound(inspection.isDamageFound())
                .ownerSigned(inspection.isOwnerSigned())
                .renterSigned(inspection.isRenterSigned())
                .createdAt(inspection.getCreatedAt())
                .mediaList(inspection.getMediaList().stream()
                        .map(m -> MediaDto.builder()
                                .id(m.getId())
                                .url(m.getUrl())
                                .mediaType(m.getMediaType())
                                .angleTag(m.getAngleTag())
                                .damageTag(m.getDamageTag())
                                .build())
                        .toList())
                .build();
    }
}
