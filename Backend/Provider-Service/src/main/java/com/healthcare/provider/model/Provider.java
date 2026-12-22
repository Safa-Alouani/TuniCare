package com.healthcare.provider.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "providers")
public class Provider {
    @Id
    private String id;

    @Indexed(unique = true)
    private String providerCode;

    private ProviderKind kind;
    private ProviderCategory category;
    private String displayName;
    private String email;
    private String phone;
    private ProviderStatus status = ProviderStatus.PENDING;

    // Embedded profile: only one profile should be populated according to kind.
    private ProfessionalProfile professionalProfile;
    private OrganizationProfile organizationProfile;

    // These are embedded because they are owned by one provider and usually read with it.
    private List<ProviderLocation> locations = new ArrayList<>();
    private Set<String> specialtyIds = new HashSet<>();
    private List<ProviderOfferedService> offeredServices = new ArrayList<>();
    private List<ProviderDocument> documents = new ArrayList<>();

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ProfessionalProfile {
        private String firstName;
        private String lastName;
        private String licenseNumber;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OrganizationProfile {
        private String legalName;
        private String registrationNumber;
        private String taxNumber;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ProviderLocation {
        private String id;
        private String name;
        private String address;
        private String city;
        private String country;
        private Double latitude;
        private Double longitude;
        private boolean main;
        private boolean active;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ProviderOfferedService {
        private String id;
        private String healthcareServiceId;
        private String locationId;
        private Integer durationMinutes;
        private boolean active;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ProviderDocument {
        private String id;
        private String documentType;
        // Store the object-storage key/URL here, not the binary file itself.
        private String storageKey;
        private LocalDate issueDate;
        private LocalDate expiryDate;
        private VerificationStatus verificationStatus;
        private String rejectionReason;
    }
}
