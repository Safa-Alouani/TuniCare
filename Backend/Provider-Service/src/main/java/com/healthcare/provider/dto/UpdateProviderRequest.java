package com.healthcare.provider.dto;

import jakarta.validation.constraints.Email;

public record UpdateProviderRequest(
        String displayName,
        @Email String email,
        String phone
) {}
