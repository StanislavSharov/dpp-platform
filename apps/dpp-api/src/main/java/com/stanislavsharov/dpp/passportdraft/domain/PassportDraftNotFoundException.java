package com.stanislavsharov.dpp.passportdraft.domain;

import java.util.UUID;

public class PassportDraftNotFoundException extends RuntimeException {
    public PassportDraftNotFoundException(UUID id) {
        super("Passport draft not found: " + id);
    }
}
