package com.rently.service;

import com.rently.exception.BusinessException;
import com.rently.model.User;
import com.rently.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.Arrays;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class KycService {

    private final UserRepository userRepository;

    @Transactional
    public void verifyAadhaar(String email, MultipartFile document) {
        validateDocument(document);
        User user = getUser(email);
        
        // Simulating external OCR/KYC Verification API call
        simulateVerification();
        
        user.setAadhaarVerified(true);
        userRepository.save(user);
        log.info("Aadhaar verified for user: {}", email);
    }

    @Transactional
    public void verifyDrivingLicense(String email, MultipartFile document) {
        validateDocument(document);
        User user = getUser(email);
        
        // Simulating external OCR/KYC Verification API call
        simulateVerification();
        
        user.setDlVerified(true);
        userRepository.save(user);
        log.info("Driving License verified for user: {}", email);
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

    private void simulateVerification() {
        try {
            // Simulate processing time
            Thread.sleep(1500);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
