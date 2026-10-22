package com.stanislavsharov.dpp.common.validation;

import com.stanislavsharov.dpp.common.api.InvalidParameterException;
import java.util.UUID;

public final class Identifiers {
    private Identifiers() {}

    public static void requireId(UUID id, String name) {
        if (id == null || (id.getMostSignificantBits() == 0 && id.getLeastSignificantBits() == 0)) {
            throw new InvalidParameterException(name + " must be a non-zero UUID");
        }
    }
}
