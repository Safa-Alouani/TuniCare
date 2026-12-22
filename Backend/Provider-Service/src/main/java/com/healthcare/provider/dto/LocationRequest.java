package com.healthcare.provider.dto;

import jakarta.validation.constraints.NotBlank;

public record LocationRequest(
        @NotBlank String name,
        @NotBlank String address,
        @NotBlank String city,
        @NotBlank String country,
        Double latitude,
        Double longitude,
        boolean main,
        boolean active
) {}
