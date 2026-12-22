package com.healthcare.provider.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDate;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "provider_affiliations")
public class ProviderAffiliation {
    @Id
    private String id;
    private String professionalProviderId;
    private String facilityProviderId;
    private String role;
    private LocalDate startDate;
    private LocalDate endDate;
    private boolean active;
}
