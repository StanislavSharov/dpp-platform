package com.stanislavsharov.dpp.user.api.dto;


import java.util.UUID;
import java.time.Instant;

public record UserResponse(UUID id, String email, String lastName, String firstName, Instant createdAt, Instant updatedAt) {}
