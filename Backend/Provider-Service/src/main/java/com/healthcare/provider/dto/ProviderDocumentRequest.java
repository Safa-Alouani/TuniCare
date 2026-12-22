package com.healthcare.provider.dto;

import jakarta.validation.constraints.NotBlank;

import java.time.LocalDate;

public record ProviderDocumentRequest(
        @NotBlank String documentType,
        @NotBlank String storageKey,
        LocalDate issueDate,
        LocalDate expiryDate
) {}
