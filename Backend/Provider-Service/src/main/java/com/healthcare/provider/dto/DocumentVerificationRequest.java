package com.healthcare.provider.dto;

import com.healthcare.provider.model.VerificationStatus;
import jakarta.validation.constraints.NotNull;

public record DocumentVerificationRequest(
        @NotNull VerificationStatus status,
        String rejectionReason
) {}
