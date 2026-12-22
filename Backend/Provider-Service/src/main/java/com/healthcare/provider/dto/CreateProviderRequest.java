package com.healthcare.provider.dto;

import com.healthcare.provider.model.ProviderCategory;
import com.healthcare.provider.model.ProviderKind;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record CreateProviderRequest(
        @NotBlank String providerCode,
        @NotNull ProviderKind kind,
        @NotNull ProviderCategory category,
        @NotBlank String displayName,
        @Email String email,
        @NotBlank String phone,
        @Valid ProfessionalProfileRequest professionalProfile,
        @Valid OrganizationProfileRequest organizationProfile
) {
    public record ProfessionalProfileRequest(
            @NotBlank String firstName,
            @NotBlank String lastName,
            @NotBlank String licenseNumber
    ) {}

    public record OrganizationProfileRequest(
            @NotBlank String legalName,
            @NotBlank String registrationNumber,
            String taxNumber
    ) {}
}
