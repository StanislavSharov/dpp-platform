package com.stanislavsharov.dpp.bulkimport.api.dto;

import java.util.List;

/** File errors have no reliable record position; row errors belong to individual rows. */
public record CsvReadResult(CsvHeaderResult header, List<CsvRowResult> rows, List<CsvRowError> errors) {
    public CsvReadResult {
        java.util.Objects.requireNonNull(header, "header cannot be null");
        rows = List.copyOf(rows);
        errors = List.copyOf(errors);
    }

    public boolean valid() {
        return errors.isEmpty() && header.valid() && rows.stream().allMatch(CsvRowResult::valid);
    }
}
