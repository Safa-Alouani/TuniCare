package com.healthcare.provider.repository;

import com.healthcare.provider.model.ProviderAffiliation;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface ProviderAffiliationRepository extends MongoRepository<ProviderAffiliation, String> {
    List<ProviderAffiliation> findByProfessionalProviderId(String providerId);
    List<ProviderAffiliation> findByFacilityProviderId(String providerId);
}
