package com.stanislavsharov.dpp.passportdraft.api.dto;

import java.time.Instant;
import java.util.*;
import com.stanislavsharov.dpp.passportdraft.domain.DraftStatus;

public record PassportDraftResponse(UUID id, UUID passportId, UUID schemaVersionId, String title,
                                    Map<String, Object> data, Instant createdAt, Instant updatedAt, long version,
                                    DraftStatus status, Instant validatedAt) {}
