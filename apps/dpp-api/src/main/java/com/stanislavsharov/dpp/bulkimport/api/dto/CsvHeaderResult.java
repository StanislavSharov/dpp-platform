package com.stanislavsharov.dpp.bulkimport.api.dto;

import java.util.List;

public record CsvHeaderResult(List<String> headers, List<CsvHeaderError> errors) {
    public CsvHeaderResult {
        headers = List.copyOf(headers);
        errors = List.copyOf(errors);
    }

    public boolean valid() {
        return errors.isEmpty();
    }
}
