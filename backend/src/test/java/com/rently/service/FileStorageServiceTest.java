package com.rently.service;

import com.rently.exception.BusinessException;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import static org.junit.jupiter.api.Assertions.*;

class FileStorageServiceTest {

    private final FileStorageService fileStorageService = new FileStorageService();

    @Test
    void storeFileShouldRejectSpoofedExecutableWithJpegMime() {
        MockMultipartFile spoofed = new MockMultipartFile(
                "file", "../../evil.jsp", "image/jpeg", "<% out.println(1); %>".getBytes());

        assertThrows(BusinessException.class, () ->
                fileStorageService.storeFile(spoofed, "kyc/999", FileStorageService.KYC_TYPES, 5_000_000L, "test"));
    }

    @Test
    void loadFileShouldRejectPathTraversalFilename() {
        assertThrows(BusinessException.class, () ->
                fileStorageService.loadFile("kyc/1", "../secret.txt"));
    }

    @Test
    void storeFileShouldAcceptValidPngMagicBytesAndSanitizeName() {
        byte[] pngHeader = new byte[]{(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0};
        MockMultipartFile validPng = new MockMultipartFile("file", "../../bad name.png", "image/png", pngHeader);

        String savedName = fileStorageService.storeFile(
                validPng, "test-tmp", FileStorageService.IMAGE_TYPES, 5_000_000L, "img");
        try {
            assertTrue(savedName.startsWith("img_"));
            assertTrue(savedName.endsWith(".png"));
            assertFalse(savedName.contains(".."));
            assertFalse(savedName.contains(" "));
        } finally {
            fileStorageService.deleteDirectory("test-tmp");
        }
    }
}
