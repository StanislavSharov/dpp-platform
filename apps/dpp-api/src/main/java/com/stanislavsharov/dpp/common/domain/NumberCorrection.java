package com.stanislavsharov.dpp.common.domain;

public record NumberCorrection(String newNumber, String reason, Long expectedVersion) {
    public static final int MAX_NUMBER_LENGTH = 255;
    public static final int MAX_REASON_LENGTH = 1000;

    public NumberCorrection {
        if (newNumber == null || newNumber.isBlank() || newNumber.length() > MAX_NUMBER_LENGTH) {
            throw new DomainValidationException("newNumber", "must contain between 1 and 255 characters");
        }
        if (reason == null || reason.isBlank() || reason.length() > MAX_REASON_LENGTH) {
            throw new DomainValidationException("reason", "must contain between 1 and 1000 characters");
        }
        ExpectedVersion.requireValid(expectedVersion);
    }

    public void checkAgainst(String oldNumber, long actualVersion) {
        ExpectedVersion.check(actualVersion, expectedVersion);
        if (newNumber.equals(oldNumber)) {
            throw new BusinessException(BusinessError.NUMBER_UNCHANGED);
        }
    }
}
