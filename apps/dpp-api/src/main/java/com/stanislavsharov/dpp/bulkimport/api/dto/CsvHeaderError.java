package com.stanislavsharov.dpp.bulkimport.api.dto;

/** Column is one-based; null means that the problem concerns the whole header. */
public record CsvHeaderError(String code, Integer column, String message) {
}
