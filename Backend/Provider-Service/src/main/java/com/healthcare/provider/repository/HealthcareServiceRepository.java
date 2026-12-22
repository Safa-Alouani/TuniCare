package com.healthcare.provider.repository;

import com.healthcare.provider.model.HealthcareService;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Optional;

public interface HealthcareServiceRepository extends MongoRepository<HealthcareService, String> {
    boolean existsByCode(String code);
    Optional<HealthcareService> findByCode(String code);
}
