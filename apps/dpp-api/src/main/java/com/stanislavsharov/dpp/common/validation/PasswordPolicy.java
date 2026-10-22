package com.stanislavsharov.dpp.common.validation;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Set;

public final class PasswordPolicy {
    public static final String MESSAGE = "Password must contain at least 15 characters, at most 72 UTF-8 bytes, and must not be a common or repeated password";
    private static final Set<String> COMMON = Set.of(
            "123456789012345", "1234567890123456", "12345678901234567890",
            "passwordpassword", "password123456789", "qwertyuiopasdfgh", "qwertyuiopasdfghjkl");

    private PasswordPolicy() {}

    // Login only applies the encoder's input limit, preserving existing passwords.
    public static boolean isValidInput(String value) {
        return value != null && !value.isBlank() && value.length() <= 72
                && value.getBytes(StandardCharsets.UTF_8).length <= 72;
    }

    public static boolean isStrong(String value) {
        if (!isValidInput(value) || value.codePointCount(0, value.length()) < 15
                || COMMON.contains(value.toLowerCase(Locale.ROOT))) {
            return false;
        }
        return value.codePoints().distinct().limit(2).count() > 1;
    }
}
