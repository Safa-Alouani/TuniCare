package com.healthcare.provider.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.util.List;

public record CreateAgreementRequest(
        @NotBlank String providerId,
        @NotBlank String insurerId,
        @NotBlank String agreementNumber,
        @NotNull LocalDate validFrom,
        @NotNull LocalDate validTo,
        @NotEmpty List<@Valid AgreementTariffRequest> tariffs
) {}
