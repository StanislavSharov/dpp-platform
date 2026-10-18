package com.stanislavsharov.dpp.user.api.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UserRequest(
        @NotBlank
        @Email
        @Size(max = 254)
        String email,

        @NotBlank
        String password,

        @Size(max = 100)
        String firstName,

        @Size(max = 100)
        String lastName
) {}