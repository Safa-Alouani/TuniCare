package com.healthcare.provider.dto;

import jakarta.validation.constraints.NotBlank;

public record CreateHealthcareServiceRequest(
        @NotBlank String code,
        @NotBlank String name,
        String description,
        @NotBlank String category
) {}
