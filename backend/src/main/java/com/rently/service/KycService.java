package com.rently.service;

import com.rently.exception.BusinessException;
import com.rently.model.KycDocument;
import com.rently.model.User;
import com.rently.repository.KycDocumentRepository;
import com.rently.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class KycService {

    private final UserRepository userRepository;
    private final KycDocumentRepository kycDocumentRepository;

    @Value("${app.upload.base-url:/api/uploads}")
    private String uploadBaseUrl;

    private static final String KYC_UPLOAD_DIR = "uploads/kyc";

    @Transactional
    public void verifyAadhaar(String email, MultipartFile document) {
        validateDocument(document);
        User user = getUser(email);
        
        String url = saveDocumentFile(user.getId(), document, "aadhaar");
        saveKycRecord(user, "AADHAAR", url);
        log.info("Aadhaar document submitted for verification by user: {}", email);
    }

    @Transactional
    public void verifyDrivingLicense(String email, MultipartFile document) {
        validateDocument(document);
        User user = getUser(email);
        
        String url = saveDocumentFile(user.getId(), document, "dl");
        saveKycRecord(user, "DRIVING_LICENSE", url);
        log.info("Driving License document submitted for verification by user: {}", email);
    }

    private User getUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new BusinessException("User not found"));
    }

    private void validateDocument(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException("Document file is required");
        }
        
        String contentType = file.getContentType();
        List<String> allowedTypes = Arrays.asList("image/jpeg", "image/png", "application/pdf");
        if (contentType == null || !allowedTypes.contains(contentType)) {
            throw new BusinessException("Invalid document format. Only JPG, PNG, and PDF are allowed.");
        }
        
        if (file.getSize() > 5 * 1024 * 1024) { // 5MB limit
            throw new BusinessException("Document size must not exceed 5MB");
        }
    }

    private String saveDocumentFile(Long userId, MultipartFile file, String prefix) {
        try {
            Path uploadPath = Paths.get(KYC_UPLOAD_DIR, userId.toString());
            Files.createDirectories(uploadPath);

            String originalName = file.getOriginalFilename() != null ? file.getOriginalFilename() : "doc";
            String filename = prefix + "_" + UUID.randomUUID() + "_" + originalName.replaceAll("\\s+", "_");
            Path filePath = uploadPath.resolve(filename);
            file.transferTo(filePath.toFile());

            String normalizedBaseUrl = uploadBaseUrl.endsWith("/")
                    ? uploadBaseUrl.substring(0, uploadBaseUrl.length() - 1)
                    : uploadBaseUrl;

            return normalizedBaseUrl + "/kyc/" + userId + "/" + filename;
        } catch (IOException e) {
            log.error("Failed to store KYC document", e);
            throw new BusinessException("Failed to store document file");
        }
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
