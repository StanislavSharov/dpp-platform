package com.stanislavsharov.dpp.passportdraft.api.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;
import jakarta.validation.constraints.PositiveOrZero;

public record SubmitPassportDraftRequest(@JsonProperty(required = true) @JsonSetter(nulls = Nulls.FAIL)
                                         @PositiveOrZero long expectedVersion) {}
