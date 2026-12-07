package ru.remkomstroy.service.support;

import jakarta.enterprise.context.ApplicationScoped;

import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

@ApplicationScoped
public class PasswordHasher {
    private static final int ITERATIONS = 600_000;
    private static final byte[] DUMMY_SALT = new byte[16];
    private final SecureRandom random = new SecureRandom();

    public String hash(String password) {
        byte[] salt = new byte[16];
        random.nextBytes(salt);
        var encoder = Base64.getEncoder();
        return "pbkdf2-sha256$"
                + encoder.encodeToString(salt)
                + "$"
                + encoder.encodeToString(derive(password, salt));
    }

    public boolean verify(String password, String encoding) {
        if (encoding == null) {
            derive(password, DUMMY_SALT);
            return false;
        }
        String[] parts = encoding.split("\\$", -1);
        if (parts.length != 3 || !parts[0].equals("pbkdf2-sha256")) {
            return false;
        }
        try {
            var decoder = Base64.getDecoder();
            return MessageDigest.isEqual(
                    derive(password, decoder.decode(parts[1])), decoder.decode(parts[2]));
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }

    private byte[] derive(String password, byte[] salt) {
        PBEKeySpec key = new PBEKeySpec(password.toCharArray(), salt, ITERATIONS, 256);
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                    .generateSecret(key)
                    .getEncoded();
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("PBKDF2 недоступен", ex);
        } finally {
            key.clearPassword();
        }
    }
}
