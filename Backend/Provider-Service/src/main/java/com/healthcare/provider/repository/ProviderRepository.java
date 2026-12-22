package com.healthcare.provider.repository;

import com.healthcare.provider.model.Provider;
import com.healthcare.provider.model.ProviderCategory;
import com.healthcare.provider.model.ProviderStatus;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.Optional;

public interface ProviderRepository extends MongoRepository<Provider, String> {
    boolean existsByProviderCode(String providerCode);
    Optional<Provider> findByProviderCode(String providerCode);
    List<Provider> findByCategory(ProviderCategory category);
    List<Provider> findByStatus(ProviderStatus status);
    List<Provider> findByCategoryAndStatus(ProviderCategory category, ProviderStatus status);
    List<Provider> findByDisplayNameContainingIgnoreCase(String displayName);
}
