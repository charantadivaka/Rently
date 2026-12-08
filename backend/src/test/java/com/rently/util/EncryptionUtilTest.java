package com.rently.util;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;

class EncryptionUtilTest {

    @Test
    void testEncryptDecryptWith32ByteKey() {
        EncryptionUtil util = new EncryptionUtil();
        ReflectionTestUtils.setField(util, "secretKey", "12345678901234567890123456789012");

        String encrypted = util.encrypt("Hello Rently!");
        assertNotEquals("Hello Rently!", encrypted);
        assertEquals("Hello Rently!", util.decrypt(encrypted));
    }

    @Test
    void testEncryptDecryptWithNonStandardKeyLength() {
        EncryptionUtil util = new EncryptionUtil();
        ReflectionTestUtils.setField(util, "secretKey", "non_standard_37_byte_fallback_secret_");

        String encrypted = util.encrypt("Secret chat message");
        assertEquals("Secret chat message", util.decrypt(encrypted));
    }
}
