package com.stanislavsharov.dpp.auth.api.dto;

import com.stanislavsharov.dpp.common.validation.StrongPassword;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record VerifyEmailRequest(@NotBlank @Size(max = 254) String token){}