package com.healthcare.provider.dto;

import com.healthcare.provider.model.ProviderCategory;
import com.healthcare.provider.model.ProviderStatus;

public record ProviderSummary(String id, String displayName, ProviderCategory category,
                              ProviderStatus status, boolean active) {}
