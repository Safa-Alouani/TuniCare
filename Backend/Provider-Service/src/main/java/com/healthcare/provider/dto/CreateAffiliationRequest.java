package com.healthcare.provider.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

public record CreateAffiliationRequest(
        @NotBlank String professionalProviderId,
        @NotBlank String facilityProviderId,
        @NotBlank String role,
        @NotNull LocalDate startDate,
        LocalDate endDate
) {}
