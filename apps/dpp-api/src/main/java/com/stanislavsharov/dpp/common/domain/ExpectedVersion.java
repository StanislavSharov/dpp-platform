package com.stanislavsharov.dpp.common.domain;

public final class ExpectedVersion {
    private ExpectedVersion() {}

    public static long requireValid(Long expectedVersion) {
        if (expectedVersion == null || expectedVersion < 0) {
            throw new DomainValidationException("expectedVersion", "must be present and non-negative");
        }
        return expectedVersion;
    }

    public static void check(long actualVersion, Long expectedVersion) {
        if (actualVersion != requireValid(expectedVersion)) {
            throw new BusinessException(BusinessError.CONCURRENT_MODIFICATION);
        }
    }
}
