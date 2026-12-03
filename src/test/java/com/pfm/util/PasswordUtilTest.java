package com.pfm.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PasswordUtilTest {

    @Test
    void hashAndVerify_validPassword_succeeds() {
        String hash = PasswordUtil.hashPassword("S3cure!Pass#2026");

        assertNotNull(hash);
        assertTrue(hash.startsWith("pbkdf2_sha256:v1:600000:"));
        assertTrue(PasswordUtil.verifyPassword("S3cure!Pass#2026", hash));
    }

    @Test
    void verifyPassword_incorrectPassword_fails() {
        String hash = PasswordUtil.hashPassword("CorrectHorseBatteryStaple");

        assertFalse(PasswordUtil.verifyPassword("WrongPassword", hash));
    }

    @Test
    void hashPassword_samePasswordTwice_producesDifferentSaltedHashes() {
        String hash1 = PasswordUtil.hashPassword("SamePassword123!");
        String hash2 = PasswordUtil.hashPassword("SamePassword123!");

        assertNotEquals(hash1, hash2);
        assertTrue(PasswordUtil.verifyPassword("SamePassword123!", hash1));
        assertTrue(PasswordUtil.verifyPassword("SamePassword123!", hash2));
    }

    @Test
    void hashPassword_nullOrEmpty_rejected() {
        assertThrows(IllegalArgumentException.class, () -> PasswordUtil.hashPassword(null));
        assertThrows(IllegalArgumentException.class, () -> PasswordUtil.hashPassword(""));
        assertThrows(IllegalArgumentException.class, () -> PasswordUtil.hashPassword("   "));
    }

    @Test
    void verifyPassword_nullOrEmptyPassword_failsSafely() {
        String hash = PasswordUtil.hashPassword("ValidPass123!");

        assertFalse(PasswordUtil.verifyPassword(null, hash));
        assertFalse(PasswordUtil.verifyPassword("", hash));
        assertFalse(PasswordUtil.verifyPassword("   ", hash));
    }

    @Test
    void verifyPassword_malformedStoredHash_failsSafely() {
        assertFalse(PasswordUtil.verifyPassword("Secret123!", null));
        assertFalse(PasswordUtil.verifyPassword("Secret123!", ""));
        assertFalse(PasswordUtil.verifyPassword("Secret123!", "not-a-valid-hash"));
        assertFalse(PasswordUtil.verifyPassword("Secret123!", "pbkdf2_sha256:v1:notanumber:AAAA:BBBB"));
        assertFalse(PasswordUtil.verifyPassword("Secret123!", "pbkdf2_sha256:v1:0:AAAA:BBBB"));
        assertFalse(PasswordUtil.verifyPassword("Secret123!", "pbkdf2_sha256:v1:600000:!!!:BBBB"));
        assertFalse(PasswordUtil.verifyPassword("Secret123!", "pbkdf2_sha256:v1:600000::BBBB"));
        assertFalse(PasswordUtil.verifyPassword("Secret123!", "pbkdf2_sha256:v1:600000:AAAA:"));
    }

    @Test
    void verifyPassword_unsupportedHashFormatOrVersion_failsSafely() {
        String validHash = PasswordUtil.hashPassword("Secret123!");
        String wrongAlg = validHash.replaceFirst("^pbkdf2_sha256:", "md5:");
        String wrongVersion = validHash.replaceFirst(":v1:", ":v99:");

        assertFalse(PasswordUtil.verifyPassword("Secret123!", wrongAlg));
        assertFalse(PasswordUtil.verifyPassword("Secret123!", wrongVersion));
    }

    @Test
    void verifyPassword_maliciousOrOutOfBoundsIterations_failsSafely() {
        String validHash = PasswordUtil.hashPassword("Secret123!");
        String tooLowOne = validHash.replace(":600000:", ":1:");
        String tooLowBoundary = validHash.replace(":600000:", ":99999:");
        String tooHighBoundary = validHash.replace(":600000:", ":2000001:");
        String tooHighHuge = validHash.replace(":600000:", ":99999999999999:");
        String negativeIter = validHash.replace(":600000:", ":-600000:");
        String plusSignIter = validHash.replace(":600000:", ":+600000:");

        assertFalse(PasswordUtil.verifyPassword("Secret123!", tooLowOne));
        assertFalse(PasswordUtil.verifyPassword("Secret123!", tooLowBoundary));
        assertFalse(PasswordUtil.verifyPassword("Secret123!", tooHighBoundary));
        assertFalse(PasswordUtil.verifyPassword("Secret123!", tooHighHuge));
        assertFalse(PasswordUtil.verifyPassword("Secret123!", negativeIter));
        assertFalse(PasswordUtil.verifyPassword("Secret123!", plusSignIter));
    }

    @Test
    void verifyPassword_invalidSaltOrDigestLength_failsSafely() {
        String shortSalt = "pbkdf2_sha256:v1:600000:AA==:AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=";
        String shortDigest = "pbkdf2_sha256:v1:600000:AAAAAAAAAAAAAAAAAAAAAA==:AAAAAA==";
        String dummyHash = "pbkdf2_sha256:v1:600000:AAAAAAAAAAAAAAAAAAAAAA==:AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=";

        assertFalse(PasswordUtil.verifyPassword("Secret123!", shortSalt));
        assertFalse(PasswordUtil.verifyPassword("Secret123!", shortDigest));
        assertFalse(PasswordUtil.verifyPassword("Secret123!", dummyHash));
    }

    @Test
    void passwordExceedingMaxLength_rejected() {
        String oversized = "a".repeat(1025);
        String validHash = PasswordUtil.hashPassword("Secret123!");

        assertThrows(IllegalArgumentException.class, () -> PasswordUtil.hashPassword(oversized));
        assertFalse(PasswordUtil.verifyPassword(oversized, validHash));
    }
}
