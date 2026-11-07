package com.stanislavsharov.dpp.bulkimport.api.dto;

/** Column is one-based; null means that the problem concerns the whole record. */
public record CsvRowError(String code, Integer column, String message) {}
