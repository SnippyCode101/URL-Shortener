package com.example.urlshortener.util;

import java.security.SecureRandom;

/**
 * Base62 encoding (A-Z, a-z, 0-9) for short codes.
 * URL-safe and case-sensitive.
 */
public final class Base62Encoder {

    private static final char[] ALPHABET =
            "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789".toCharArray();
    private static final int BASE = ALPHABET.length;
    private static final SecureRandom RANDOM = new SecureRandom();

    private Base62Encoder() {
    }

    /** Generates a random base62 code of the given length. */
    public static String generate(int length) {
        if (length <= 0) {
            throw new IllegalArgumentException("length must be positive");
        }
        char[] code = new char[length];
        for (int i = 0; i < length; i++) {
            code[i] = ALPHABET[RANDOM.nextInt(BASE)];
        }
        return new String(code);
    }

    /** Encodes a non-negative long as a base62 string (deterministic codes). */
    public static String encode(long value) {
        if (value < 0) {
            throw new IllegalArgumentException("value must be non-negative");
        }
        if (value == 0) {
            return String.valueOf(ALPHABET[0]);
        }
        StringBuilder sb = new StringBuilder();
        long v = value;
        while (v > 0) {
            sb.append(ALPHABET[(int) (v % BASE)]);
            v /= BASE;
        }
        return sb.reverse().toString();
    }
}