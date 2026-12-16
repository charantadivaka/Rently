package com.rently.util;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Slf4j
@Component
public class EncryptionUtil {

    private static final String ALGORITHM = "AES";
    private static final String CIPHER_TRANSFORMATION = "AES/GCM/NoPadding";
    private static final int GCM_IV_LENGTH = 12;
    private static final int GCM_TAG_LENGTH = 128;
    private static final String DEV_FALLBACK_KEY = "changeme_12345678901234567890123";
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    @Autowired(required = false)
    private Environment environment;

    @Value("${chat.encryption.key}")
    private String secretKey;

    @PostConstruct
    public void validateConfiguration() {
        if (secretKey == null || secretKey.length() < 16) {
            throw new IllegalStateException("CHAT_ENCRYPTION_KEY must be at least 16 characters");
        }
        boolean isDev = environment != null && Arrays.asList(environment.getActiveProfiles()).contains("dev");
        if (!isDev && DEV_FALLBACK_KEY.equals(secretKey)) {
            throw new IllegalStateException("Default dev CHAT_ENCRYPTION_KEY must not be used outside the 'dev' profile");
        }
    }

    private SecretKeySpec resolveKeySpec() {
        if (secretKey == null || secretKey.length() < 16) {
            log.error("Invalid encryption key length");
            throw new RuntimeException("Encryption key must be at least 16 characters");
        }
        try {
            byte[] raw = secretKey.getBytes(StandardCharsets.UTF_8);
            byte[] aesKey = (raw.length == 16 || raw.length == 24 || raw.length == 32)
                    ? raw
                    : MessageDigest.getInstance("SHA-256").digest(raw);
            return new SecretKeySpec(aesKey, ALGORITHM);
        } catch (Exception e) {
            log.error("Failed to initialize AES key: {}", e.getMessage());
            throw new RuntimeException("Encryption key error");
        }
    }

    public String encrypt(String plainText) {
        if (!StringUtils.hasText(plainText)) return plainText;
        try {
            byte[] iv = new byte[GCM_IV_LENGTH];
            SECURE_RANDOM.nextBytes(iv);

            SecretKeySpec keySpec = resolveKeySpec();
            GCMParameterSpec gcmParameterSpec = new GCMParameterSpec(GCM_TAG_LENGTH, iv);

            Cipher cipher = Cipher.getInstance(CIPHER_TRANSFORMATION);
            cipher.init(Cipher.ENCRYPT_MODE, keySpec, gcmParameterSpec);

            byte[] encryptedBytes = cipher.doFinal(plainText.getBytes(StandardCharsets.UTF_8));

            ByteBuffer byteBuffer = ByteBuffer.allocate(iv.length + encryptedBytes.length);
            byteBuffer.put(iv);
            byteBuffer.put(encryptedBytes);

            return Base64.getEncoder().encodeToString(byteBuffer.array());
        } catch (Exception e) {
            log.error("Error encrypting message: {}", e.getMessage());
            throw new RuntimeException("Encryption error");
        }
    }

    public String decrypt(String encryptedText) {
        if (!StringUtils.hasText(encryptedText)) return encryptedText;
        try {
            byte[] cipherMessage = Base64.getDecoder().decode(encryptedText);
            if (cipherMessage.length < GCM_IV_LENGTH + (GCM_TAG_LENGTH / 8)) {
                throw new IllegalArgumentException("Invalid encrypted payload");
            }

            byte[] iv = new byte[GCM_IV_LENGTH];
            System.arraycopy(cipherMessage, 0, iv, 0, GCM_IV_LENGTH);

            byte[] encryptedBytes = new byte[cipherMessage.length - GCM_IV_LENGTH];
            System.arraycopy(cipherMessage, GCM_IV_LENGTH, encryptedBytes, 0, cipherMessage.length - GCM_IV_LENGTH);

            SecretKeySpec keySpec = resolveKeySpec();
            GCMParameterSpec gcmParameterSpec = new GCMParameterSpec(GCM_TAG_LENGTH, iv);

            Cipher cipher = Cipher.getInstance(CIPHER_TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, keySpec, gcmParameterSpec);

            byte[] decryptedBytes = cipher.doFinal(encryptedBytes);
            return new String(decryptedBytes, StandardCharsets.UTF_8);
        } catch (Exception e) {
            log.error("Error decrypting message: {}", e.getMessage());
            throw new RuntimeException("Decryption error");
        }
    }
}
