package com.rently.dto.kyc;

import com.rently.model.KycDocument;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class KycDocumentDto {
    private Long id;
    private Long userId;
    private String userName;
    private String userEmail;
    private String docType;
    private String docUrl;
    private String status;
    private String rejectionReason;
    private LocalDateTime createdAt;

    public static KycDocumentDto fromEntity(KycDocument doc) {
        return KycDocumentDto.builder()
                .id(doc.getId())
                .userId(doc.getUser().getId())
                .userName(doc.getUser().getName())
                .userEmail(doc.getUser().getEmail())
                .docType(doc.getDocType())
                .docUrl(doc.getDocUrl())
                .status(doc.getStatus())
                .rejectionReason(doc.getRejectionReason())
                .createdAt(doc.getCreatedAt())
                .build();
    }
}
