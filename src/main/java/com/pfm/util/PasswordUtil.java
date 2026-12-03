package com.pfm.util;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.security.spec.InvalidKeySpecException;
import java.util.Arrays;
import java.util.Base64;

/**
 * Utility for hashing and verifying passwords using PBKDF2WithHmacSHA256.
 * Stored format: {@code pbkdf2_sha256:v1:<iterations>:<base64Salt>:<base64Hash>}.
 */
public final class PasswordUtil {

    private static final String ALGORITHM = "PBKDF2WithHmacSHA256";
    private static final String FORMAT_ID = "pbkdf2_sha256";
    private static final String VERSION = "v1";
    private static final int ITERATIONS = 600_000;
    private static final int MIN_ITERATIONS = 100_000;
    private static final int MAX_ITERATIONS = 2_000_000;
    private static final int SALT_BYTES = 16;
    private static final int KEY_LENGTH_BITS = 256;
    private static final int KEY_LENGTH_BYTES = KEY_LENGTH_BITS / 8;
    private static final int MAX_PASSWORD_LENGTH = 1024;

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private PasswordUtil() {
    }

    /**
     * Hashes a raw password using a unique random salt and PBKDF2WithHmacSHA256.
     *
     * @throws IllegalArgumentException if {@code rawPassword} is null, blank, or exceeds max length
     */
    public static String hashPassword(String rawPassword) {
        if (rawPassword == null || rawPassword.isBlank()) {
            throw new IllegalArgumentException("Password must not be null or empty");
        }
        if (rawPassword.length() > MAX_PASSWORD_LENGTH) {
            throw new IllegalArgumentException("Password exceeds maximum allowed length");
        }

        byte[] salt = new byte[SALT_BYTES];
        SECURE_RANDOM.nextBytes(salt);

        char[] chars = rawPassword.toCharArray();
        try {
            byte[] hash = pbkdf2(chars, salt, ITERATIONS, KEY_LENGTH_BITS);
            Base64.Encoder encoder = Base64.getEncoder();
            return FORMAT_ID + ":" + VERSION + ":" + ITERATIONS + ":"
                    + encoder.encodeToString(salt) + ":"
                    + encoder.encodeToString(hash);
        } finally {
            Arrays.fill(chars, '\0');
        }
    }

    /**
     * Verifies a raw password against a stored PBKDF2 hash in constant time.
     * Malformed, null, out-of-bounds, or unsupported hash formats safely return {@code false}.
     */
    public static boolean verifyPassword(String rawPassword, String storedHash) {
        if (rawPassword == null || rawPassword.isBlank()
                || rawPassword.length() > MAX_PASSWORD_LENGTH
                || storedHash == null || storedHash.isBlank()) {
            return false;
        }

        String[] parts = storedHash.split(":", -1);
        if (parts.length != 5) {
            return false;
        }
        if (!FORMAT_ID.equals(parts[0]) || !VERSION.equals(parts[1])) {
            return false;
        }
        if (!isAsciiDigits(parts[2])) {
            return false;
        }

        int iterations;
        try {
            iterations = Integer.parseInt(parts[2]);
        } catch (NumberFormatException e) {
            return false;
        }
        if (iterations < MIN_ITERATIONS || iterations > MAX_ITERATIONS) {
            return false;
        }

        byte[] salt;
        byte[] expectedHash;
        try {
            Base64.Decoder decoder = Base64.getDecoder();
            salt = decoder.decode(parts[3]);
            expectedHash = decoder.decode(parts[4]);
        } catch (IllegalArgumentException e) {
            return false;
        }
        if (salt.length != SALT_BYTES || expectedHash.length != KEY_LENGTH_BYTES) {
            return false;
        }

        char[] chars = rawPassword.toCharArray();
        try {
            byte[] actualHash = pbkdf2(chars, salt, iterations, KEY_LENGTH_BITS);
            return MessageDigest.isEqual(expectedHash, actualHash);
        } finally {
            Arrays.fill(chars, '\0');
        }
    }

    private static boolean isAsciiDigits(String value) {
        if (value.isEmpty()) {
            return false;
        }
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c < '0' || c > '9') {
                return false;
            }
        }
        return true;
    }

    private static byte[] pbkdf2(char[] password, byte[] salt, int iterations, int keyLengthBits) {
        PBEKeySpec spec = new PBEKeySpec(password, salt, iterations, keyLengthBits);
        try {
            SecretKeyFactory factory = SecretKeyFactory.getInstance(ALGORITHM);
            return factory.generateSecret(spec).getEncoded();
        } catch (NoSuchAlgorithmException | InvalidKeySpecException e) {
            throw new IllegalStateException("Password hashing unavailable", e);
        } finally {
            spec.clearPassword();
        }
    }
}
