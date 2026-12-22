package com.healthcare.provider.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "network_agreements")
public class NetworkAgreement {
    @Id
    private String id;

    private String providerId;
    // This ID belongs to Insurance Service. It is not a MongoDB DBRef or foreign key.
    private String insurerId;

    @Indexed(unique = true)
    private String agreementNumber;

    private AgreementStatus status = AgreementStatus.DRAFT;
    private LocalDate validFrom;
    private LocalDate validTo;
    private List<AgreementTariff> tariffs = new ArrayList<>();
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AgreementTariff {
        private String healthcareServiceId;
        private BigDecimal agreedAmount;
        private String currency;
    }
}
