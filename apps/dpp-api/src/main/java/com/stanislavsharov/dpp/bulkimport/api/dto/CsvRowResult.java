package com.stanislavsharov.dpp.bulkimport.api.dto;

import java.util.List;

/** Logical CSV record number, including the header as record 1, not a physical line number. */
public record CsvRowResult(long rowNumber, List<String> values, List<CsvRowError> errors) {
    public CsvRowResult {
        values = List.copyOf(values);
        errors = List.copyOf(errors);
    }

    public boolean valid() {
        return errors.isEmpty();
    }
}
