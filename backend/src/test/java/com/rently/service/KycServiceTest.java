package com.rently.service;

import com.rently.exception.BusinessException;
import com.rently.model.KycDocument;
import com.rently.model.User;
import com.rently.repository.KycDocumentRepository;
import com.rently.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class KycServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private KycDocumentRepository kycDocumentRepository;
    @Mock private FileStorageService fileStorageService;

    @InjectMocks
    private KycService kycService;

    private User user;
    private MockMultipartFile docFile;

    @BeforeEach
    void setUp() {
        user = User.builder().id(5L).email("user@test.com").aadhaarVerified(false).dlVerified(false).build();
        docFile = new MockMultipartFile("file", "doc.jpg", "image/jpeg", "img".getBytes());
    }

    @Test
    void rejectsDuplicatePendingOrVerifiedAadhaarBeforeSavingFile() {
        when(userRepository.findByEmail("user@test.com")).thenReturn(Optional.of(user));
        when(kycDocumentRepository.existsByUserIdAndDocTypeAndStatusIn(5L, "AADHAAR", List.of("PENDING", "VERIFIED")))
                .thenReturn(true);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> kycService.verifyAadhaar("user@test.com", docFile));

        assertTrue(ex.getMessage().contains("already pending or verified"));
        verifyNoInteractions(fileStorageService);
        verify(kycDocumentRepository, never()).save(any(KycDocument.class));
    }

    @Test
    void allowsReuploadWhenPreviousSubmissionWasRejected() {
        when(userRepository.findByEmail("user@test.com")).thenReturn(Optional.of(user));
        when(kycDocumentRepository.existsByUserIdAndDocTypeAndStatusIn(5L, "DRIVING_LICENSE", List.of("PENDING", "VERIFIED")))
                .thenReturn(false);
        when(fileStorageService.storeFile(any(), eq("kyc/5"), eq(FileStorageService.KYC_TYPES), anyLong(), eq("dl")))
                .thenReturn("dl_123.jpg");

        kycService.verifyDrivingLicense("user@test.com", docFile);

        verify(kycDocumentRepository).save(argThat(doc ->
                "DRIVING_LICENSE".equals(doc.getDocType()) && "PENDING".equals(doc.getStatus())));
    }
}
