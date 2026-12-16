package com.rently.service;

import com.rently.dto.kyc.KycDocumentDto;
import com.rently.exception.BusinessException;
import com.rently.exception.ForbiddenException;
import com.rently.model.KycDocument;
import com.rently.model.User;
import com.rently.model.enums.UserRole;
import com.rently.repository.KycDocumentRepository;
import com.rently.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class KycService {

    private static final long MAX_KYC_FILE_BYTES = 5L * 1024 * 1024;

    private final UserRepository userRepository;
    private final KycDocumentRepository kycDocumentRepository;
    private final FileStorageService fileStorageService;

    @Transactional
    public void verifyAadhaar(String email, MultipartFile document) {
        User user = getUser(email);
        ensureNoActiveSubmission(user, "AADHAAR");
        String filename = fileStorageService.storeFile(
                document, "kyc/" + user.getId(), FileStorageService.KYC_TYPES, MAX_KYC_FILE_BYTES, "aadhaar");
        String url = "/api/v1/kyc/files/" + user.getId() + "/" + filename;
        saveKycRecord(user, "AADHAAR", url);
        log.info("Aadhaar document submitted for verification by user: {}", email);
    }

    @Transactional
    public void verifyDrivingLicense(String email, MultipartFile document) {
        User user = getUser(email);
        ensureNoActiveSubmission(user, "DRIVING_LICENSE");
        String filename = fileStorageService.storeFile(
                document, "kyc/" + user.getId(), FileStorageService.KYC_TYPES, MAX_KYC_FILE_BYTES, "dl");
        String url = "/api/v1/kyc/files/" + user.getId() + "/" + filename;
        saveKycRecord(user, "DRIVING_LICENSE", url);
        log.info("Driving License document submitted for verification by user: {}", email);
    }

    private void ensureNoActiveSubmission(User user, String docType) {
        if ("AADHAAR".equals(docType) && user.isAadhaarVerified()) {
            throw new BusinessException("Aadhaar is already verified");
        }
        if ("DRIVING_LICENSE".equals(docType) && user.isDlVerified()) {
            throw new BusinessException("Driving License is already verified");
        }
        if (kycDocumentRepository.existsByUserIdAndDocTypeAndStatusIn(
                user.getId(), docType, List.of("PENDING", "VERIFIED"))) {
            throw new BusinessException(docType + " document is already pending or verified");
        }
    }

    @Transactional(readOnly = true)
    public List<KycDocumentDto> getMyKycDocuments(String email) {
        User user = getUser(email);
        return kycDocumentRepository.findByUserId(user.getId()).stream()
                .map(KycDocumentDto::fromEntity)
                .toList();
    }

    public Resource loadKycFile(Long targetUserId, String filename, String requesterEmail) {
        User requester = getUser(requesterEmail);
        if (!requester.getId().equals(targetUserId) && requester.getRole() != UserRole.ADMIN) {
            throw new ForbiddenException("Not authorized to access this KYC document");
        }
        return fileStorageService.loadFile("kyc/" + targetUserId, filename);
    }

    private User getUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new BusinessException("User not found"));
    }

    private void saveKycRecord(User user, String docType, String docUrl) {
        KycDocument doc = KycDocument.builder()
                .user(user)
                .docType(docType)
                .docUrl(docUrl)
                .status("PENDING")
                .build();
        kycDocumentRepository.save(doc);
    }
}
