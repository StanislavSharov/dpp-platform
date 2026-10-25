package com.stanislavsharov.dpp.organization.api.dto;

import java.time.Instant;
import java.util.UUID;

public record OrganizationResponse(UUID id , String name, String slug, Instant createdAt, Instant updatedAt){}
