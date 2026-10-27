package com.stanislavsharov.dpp.common.api;

import com.fasterxml.jackson.annotation.JsonAnySetter;

/** Reject unsupported JSON properties instead of silently ignoring attempted immutable-field updates. */
public interface StrictRequest {
    @JsonAnySetter
    default void rejectUnknownField(String name, Object value) {
        throw new IllegalArgumentException("Unsupported request field: " + name);
    }
}
