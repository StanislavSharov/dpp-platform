package com.stanislavsharov.dpp.passportdraft.api.dto;

import java.time.Instant;
import java.util.*;

public record PassportDraftResponse(UUID id, UUID passportId, UUID schemaVersionId, String title,
                                    Map<String, Object> data, Instant createdAt, Instant updatedAt, long version) {}
