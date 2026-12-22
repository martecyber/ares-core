package com.martecyber.ares.integrations;

import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.util.Base64;

import static org.junit.jupiter.api.Assertions.*;

class CredentialEncryptionServiceTest {

    private static String key(int bytes) {
        return Base64.getEncoder().encodeToString(new byte[bytes]);
    }

    @Test
    void aThirtyTwoByteKeyRoundTrips() {
        var svc = new CredentialEncryptionService(key(32));
        var enc = svc.encrypt("secret");
        assertEquals("secret", svc.decrypt(enc.ciphertext(), enc.iv()));
    }

    @Test
    void aWrongSizedKeyDoesNotStopTheServerButSaysWhatIsWrongOnUse() {
        var svc = new CredentialEncryptionService(key(48)); // what `openssl rand -base64 48` makes
        var ex = assertThrows(ResponseStatusException.class, () -> svc.encrypt("x"));
        assertTrue(ex.getReason().contains("48 bytes"), ex.getReason());
        assertTrue(ex.getReason().contains("openssl rand -base64 32"), ex.getReason());
    }

    @Test
    void problemWithDescribesEachKindOfBadKey() {
        assertNull(CredentialEncryptionService.problemWith(key(32)));
        assertNull(CredentialEncryptionService.problemWith(key(16)));
        assertTrue(CredentialEncryptionService.problemWith(key(48)).contains("48 bytes"));
        assertTrue(CredentialEncryptionService.problemWith("not base64 !!").contains("base64"));
        assertTrue(CredentialEncryptionService.problemWith("").contains("empty"));
        assertNotNull(CredentialEncryptionService.problemWith(null));
    }
}
