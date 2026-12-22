package com.healthcare.provider.repository;

import com.healthcare.provider.model.AgreementStatus;
import com.healthcare.provider.model.NetworkAgreement;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface NetworkAgreementRepository extends MongoRepository<NetworkAgreement, String> {
    boolean existsByAgreementNumber(String agreementNumber);
    List<NetworkAgreement> findByProviderId(String providerId);
    List<NetworkAgreement> findByInsurerId(String insurerId);
    List<NetworkAgreement> findByProviderIdAndInsurerIdAndStatus(
            String providerId, String insurerId, AgreementStatus status);
}
