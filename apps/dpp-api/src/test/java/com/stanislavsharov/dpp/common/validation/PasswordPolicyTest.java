package com.stanislavsharov.dpp.common.validation;

import com.stanislavsharov.dpp.auth.api.dto.RegisterRequest;
import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PasswordPolicyTest {
    @Test
    void acceptsPassphrasesAndUnicodeWithoutCompositionRules() {
        assertTrue(PasswordPolicy.isStrong("a long memorable passphrase"));
        assertTrue(PasswordPolicy.isStrong("мій довгий секретний пароль"));
        assertTrue(PasswordPolicy.isStrong("ab".repeat(36)));
    }

    @Test
    void rejectsMissingShortCommonRepeatedAndOversizePasswords() {
        for (String value : new String[]{null, "", " ".repeat(10), "shortPass", "x".repeat(10),
                "passwordpassword", "123456789012345", "ab".repeat(37), "пароль".repeat(7)}) {
            assertFalse(PasswordPolicy.isStrong(value));
        }
        assertTrue(PasswordPolicy.isValidInput("oldpass123"));
    }

    @Test
    void acceptsTenCharactersButRejectsNine() {
        assertFalse(PasswordPolicy.isStrong("abcdefghi"));
        assertTrue(PasswordPolicy.isStrong("abcdefghij"));
        assertTrue(PasswordPolicy.isStrong("shortPassword"));
    }

    @Test
    void requestValidationUsesSamePolicy() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var validator = factory.getValidator();
            assertFalse(validator.validate(new RegisterRequest("a@example.com", "short")).isEmpty());
            assertTrue(validator.validate(new RegisterRequest("a@example.com", "a long memorable passphrase")).isEmpty());
        }
    }
}
