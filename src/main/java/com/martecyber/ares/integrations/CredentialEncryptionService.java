package com.martecyber.ares.integrations;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * AES-256-GCM encryption/decryption for integration credentials.
 * The master key is injected from application config / env var ARES_INTEGRATION_CREDENTIAL_KEY.
 */
@Service
public class CredentialEncryptionService {

    private static final String ALGORITHM  = "AES/GCM/NoPadding";
    private static final int    GCM_IV_LEN = 12; // bytes (96-bit IV recommended for GCM)
    private static final int    GCM_TAG_LEN = 128; // bits

    private static final Logger log = LoggerFactory.getLogger(CredentialEncryptionService.class);

    private final SecretKey key;
    private final String keyProblem;
    private final SecureRandom rng = new SecureRandom();

    public CredentialEncryptionService(
            @Value("${ares.integrations.credential-key}") String base64Key) {
        this.keyProblem = problemWith(base64Key);
        if (keyProblem != null) {
            // Not fatal: the rest of the platform works, and only storing or reading integration
            // credentials needs the key. Every attempt says what is wrong.
            log.error("ARES_INTEGRATION_CREDENTIAL_KEY is unusable: {}", keyProblem);
            this.key = null;
        } else {
            this.key = new SecretKeySpec(Base64.getDecoder().decode(base64Key.trim()), "AES");
        }
    }

    /** Why {@code base64Key} cannot be an AES key, or null if it can: it must be the base64 of
     *  exactly 16, 24 or 32 bytes (32 recommended: {@code openssl rand -base64 32}). */
    public static String problemWith(String base64Key) {
        if (base64Key == null || base64Key.isBlank()) return "it is empty";
        byte[] bytes;
        try {
            bytes = Base64.getDecoder().decode(base64Key.trim());
        } catch (IllegalArgumentException e) {
            return "it is not valid base64";
        }
        if (bytes.length == 16 || bytes.length == 24 || bytes.length == 32) return null;
        return "it decodes to " + bytes.length + " bytes and must be exactly 32. Generate one with: openssl rand -base64 32";
    }

    private SecretKey requireKey() {
        if (key == null) {
            throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.INTERNAL_SERVER_ERROR,
                "The server's ARES_INTEGRATION_CREDENTIAL_KEY is unusable: " + keyProblem);
        }
        return key;
    }

    public record Encrypted(byte[] ciphertext, byte[] iv) {}

    public Encrypted encrypt(String plaintext) {
        try {
            byte[] iv = new byte[GCM_IV_LEN];
            rng.nextBytes(iv);
            Cipher cipher = Cipher.getInstance(ALGORITHM);
            cipher.init(Cipher.ENCRYPT_MODE, requireKey(), new GCMParameterSpec(GCM_TAG_LEN, iv));
            byte[] ciphertext = cipher.doFinal(plaintext.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            return new Encrypted(ciphertext, iv);
        } catch (org.springframework.web.server.ResponseStatusException e) {
            throw e;
        } catch (Exception e) {
            throw new RuntimeException("Failed to encrypt credentials", e);
        }
    }

    public String decrypt(byte[] ciphertext, byte[] iv) {
        try {
            Cipher cipher = Cipher.getInstance(ALGORITHM);
            cipher.init(Cipher.DECRYPT_MODE, requireKey(), new GCMParameterSpec(GCM_TAG_LEN, iv));
            byte[] plain = cipher.doFinal(ciphertext);
            return new String(plain, java.nio.charset.StandardCharsets.UTF_8);
        } catch (org.springframework.web.server.ResponseStatusException e) {
            throw e;
        } catch (Exception e) {
            throw new RuntimeException("Failed to decrypt credentials", e);
        }
    }
}
