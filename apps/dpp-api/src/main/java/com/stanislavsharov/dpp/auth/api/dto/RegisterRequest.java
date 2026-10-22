package com.stanislavsharov.dpp.auth.api.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import com.stanislavsharov.dpp.common.validation.StrongPassword;

public record RegisterRequest (
        @NotBlank @Email @Size(max = 254) String email,
        @StrongPassword String password
) {}
