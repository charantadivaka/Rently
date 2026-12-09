package com.rently.service;

import com.rently.exception.BusinessException;
import com.rently.exception.ResourceNotFoundException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Set;
import java.util.UUID;

@Slf4j
@Service
public class FileStorageService {

    private static final Path UPLOAD_ROOT = Paths.get("uploads").toAbsolutePath().normalize();

    public static final Set<String> IMAGE_TYPES = Set.of("image/jpeg", "image/png", "image/webp");
    public static final Set<String> KYC_TYPES = Set.of("image/jpeg", "image/png", "application/pdf");
    public static final Set<String> INSPECTION_TYPES = Set.of("image/jpeg", "image/png", "image/webp", "video/mp4");

    public String storeFile(MultipartFile file, String relativeSubDir, Set<String> allowedMimeTypes, long maxSizeBytes, String prefix) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException("Uploaded file is required and cannot be empty");
        }
        if (file.getSize() > maxSizeBytes) {
            throw new BusinessException("File exceeds maximum allowed size of " + (maxSizeBytes / (1024 * 1024)) + "MB");
        }

        String contentType = file.getContentType();
        if (contentType == null || !allowedMimeTypes.contains(contentType)) {
            throw new BusinessException("Unsupported file format: " + contentType);
        }

        String extension = detectExtensionByMagicBytes(file, contentType);
        if (extension == null) {
            throw new BusinessException("File content does not match an allowed format");
        }

        Path targetDir = UPLOAD_ROOT.resolve(relativeSubDir).normalize();
        if (!targetDir.startsWith(UPLOAD_ROOT)) {
            throw new BusinessException("Invalid upload directory");
        }

        String safePrefix = (prefix != null && !prefix.isBlank()) ? prefix + "_" : "";
        String filename = safePrefix + UUID.randomUUID() + extension;
        Path targetFile = targetDir.resolve(filename).normalize();
        if (!targetFile.startsWith(targetDir)) {
            throw new BusinessException("Invalid target filename");
        }

        try {
            Files.createDirectories(targetDir);
            try (InputStream in = file.getInputStream()) {
                Files.copy(in, targetFile, StandardCopyOption.REPLACE_EXISTING);
            }
            return filename;
        } catch (IOException ex) {
            log.error("Failed to store file in {}", targetDir, ex);
            throw new BusinessException("Failed to store uploaded file");
        }
    }

    public void deleteDirectory(String relativeSubDir) {
        Path targetDir = UPLOAD_ROOT.resolve(relativeSubDir).normalize();
        if (targetDir.startsWith(UPLOAD_ROOT) && Files.exists(targetDir)) {
            try {
                org.springframework.util.FileSystemUtils.deleteRecursively(targetDir);
            } catch (IOException ignored) {}
        }
    }

    public Resource loadFile(String relativeSubDir, String filename) {
        if (filename == null || filename.contains("..") || filename.contains("/") || filename.contains("\\")) {
            throw new BusinessException("Invalid filename");
        }
        Path baseDir = UPLOAD_ROOT.resolve(relativeSubDir).normalize();
        Path filePath = baseDir.resolve(filename).normalize();
        if (!filePath.startsWith(baseDir) || !Files.exists(filePath)) {
            throw new ResourceNotFoundException("File not found: " + filename);
        }
        try {
            return new UrlResource(filePath.toUri());
        } catch (MalformedURLException ex) {
            throw new ResourceNotFoundException("File not found: " + filename);
        }
    }

    private String detectExtensionByMagicBytes(MultipartFile file, String declaredMime) {
        try (InputStream in = file.getInputStream()) {
            byte[] header = in.readNBytes(12);
            if (header.length >= 3 && (header[0] & 0xFF) == 0xFF && (header[1] & 0xFF) == 0xD8 && (header[2] & 0xFF) == 0xFF) {
                return "image/jpeg".equals(declaredMime) ? ".jpg" : null;
            }
            if (header.length >= 4 && (header[0] & 0xFF) == 0x89 && header[1] == 'P' && header[2] == 'N' && header[3] == 'G') {
                return "image/png".equals(declaredMime) ? ".png" : null;
            }
            if (header.length >= 12 && header[0] == 'R' && header[1] == 'I' && header[2] == 'F' && header[3] == 'F'
                    && header[8] == 'W' && header[9] == 'E' && header[10] == 'B' && header[11] == 'P') {
                return "image/webp".equals(declaredMime) ? ".webp" : null;
            }
            if (header.length >= 4 && header[0] == '%' && header[1] == 'P' && header[2] == 'D' && header[3] == 'F') {
                return "application/pdf".equals(declaredMime) ? ".pdf" : null;
            }
            if (header.length >= 8 && header[4] == 'f' && header[5] == 't' && header[6] == 'y' && header[7] == 'p') {
                return "video/mp4".equals(declaredMime) ? ".mp4" : null;
            }
            return null;
        } catch (IOException ex) {
            return null;
        }
    }
}
