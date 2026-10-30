package com.stanislavsharov.dpp.common.jsonschema;

public record ValidationError (String path, String keyword , String message) {}
