package dev.ams.sa.miniurl.service;

import org.springframework.stereotype.Component;

import java.security.SecureRandom;

/** Random, case-sensitive, 6-char base62 code (62^6 ≈ 56.8 billion combinations). */
@Component
public class ShortCodeGenerator {

    static final int LENGTH = 6;
    private static final char[] ALPHABET =
            "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz".toCharArray();

    private final SecureRandom random = new SecureRandom();

    public String generate() {
        char[] code = new char[LENGTH];
        for (int i = 0; i < LENGTH; i++) {
            code[i] = ALPHABET[random.nextInt(ALPHABET.length)];
        }
        return new String(code);
    }
}
