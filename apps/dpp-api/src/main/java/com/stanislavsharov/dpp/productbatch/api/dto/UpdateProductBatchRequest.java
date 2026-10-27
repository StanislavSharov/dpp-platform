package com.stanislavsharov.dpp.productbatch.api.dto;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import java.time.LocalDate;

public record UpdateProductBatchRequest(LocalDate manufacturedAt) {
    @JsonAnySetter
    public void rejectUnknownField(String name, Object value) {
        throw new IllegalArgumentException("Only manufacturedAt may be updated; use number correction for batchNumber");
    }
}
