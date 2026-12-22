package com.healthcare.provider.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

public record OfferedServiceRequest(
        @NotBlank String healthcareServiceId,
        @NotBlank String locationId,
        @Min(1) Integer durationMinutes,
        boolean active
) {}
