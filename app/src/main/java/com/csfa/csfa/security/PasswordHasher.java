package com.csfa.csfa.security;

import android.os.Build;
import android.util.Base64;

import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

public final class PasswordHasher {

    private static final String ALG_SHA256 = "PBKDF2WithHmacSHA256";
    private static final String ALG_SHA1 = "PBKDF2WithHmacSHA1";
    private static final int ITERATIONS = 210_000;
    private static final int MIN_VERIFY_ITERATIONS = 100_000;
    private static final int MAX_VERIFY_ITERATIONS = 2_000_000;
    private static final int SALT_BYTES = 16;
    private static final int KEY_BITS = 256;
    private static final SecureRandom RANDOM = new SecureRandom();
    private static String dummyHash;

    private PasswordHasher() {}

    private static String currentAlgorithm() {
        return Build.VERSION.SDK_INT >= 26 ? ALG_SHA256 : ALG_SHA1;
    }

    public static String hash(String password) {
        if (password == null) {
            throw new IllegalArgumentException("Password required");
        }
        byte[] salt = new byte[SALT_BYTES];
        RANDOM.nextBytes(salt);
        String alg = currentAlgorithm();
        try {
            byte[] h = derive(password, salt, ITERATIONS, KEY_BITS, alg);
            try {
                return alg + "$" + ITERATIONS + "$" + enc(salt) + "$" + enc(h);
            } finally {
                Arrays.fill(h, (byte) 0);
            }
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Password hashing unavailable", e);
        }
    }

    public static boolean verify(String password, String stored) {
        if (password == null || stored == null) return false;
        try {
            String[] p = stored.split("\\$");
            if (p.length != 4) return false;
            String alg = p[0];
            if (!ALG_SHA256.equals(alg) && !ALG_SHA1.equals(alg)) return false;
            int iterations = Integer.parseInt(p[1]);
            if (iterations < MIN_VERIFY_ITERATIONS || iterations > MAX_VERIFY_ITERATIONS) return false;
            byte[] salt = Base64.decode(p[2], Base64.NO_WRAP);
            byte[] expected = Base64.decode(p[3], Base64.NO_WRAP);
            if (salt.length < SALT_BYTES || expected.length != KEY_BITS / 8) return false;
            byte[] actual = derive(password, salt, iterations, expected.length * 8, alg);
            try {
                return MessageDigest.isEqual(expected, actual);
            } finally {
                Arrays.fill(actual, (byte) 0);
                Arrays.fill(expected, (byte) 0);
            }
        } catch (Exception e) {
            return false;
        }
    }

    public static boolean needsRehash(String stored) {
        if (stored == null) return true;
        String[] p = stored.split("\\$");
        if (p.length != 4) return true;
        if (!currentAlgorithm().equals(p[0])) return true;
        try {
            return Integer.parseInt(p[1]) < ITERATIONS;
        } catch (NumberFormatException e) {
            return true;
        }
    }

    public static synchronized void verifyDummy(String password) {
        if (dummyHash == null) {
            dummyHash = hash("csfa-dummy-password-1");
            return;
        }
        verify(password == null ? "" : password, dummyHash);
    }

    private static byte[] derive(String password, byte[] salt, int iterations, int bits, String alg)
            throws GeneralSecurityException {
        char[] chars = password.toCharArray();
        PBEKeySpec spec = new PBEKeySpec(chars, salt, iterations, bits);
        try {
            return SecretKeyFactory.getInstance(alg).generateSecret(spec).getEncoded();
        } finally {
            Arrays.fill(chars, '\0');
            spec.clearPassword();
        }
    }

    private static String enc(byte[] b) {
        return Base64.encodeToString(b, Base64.NO_WRAP);
    }
}
