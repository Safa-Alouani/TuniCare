package com.healthcare.provider.repository;

import com.healthcare.provider.model.Specialty;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Optional;

public interface SpecialtyRepository extends MongoRepository<Specialty, String> {
    boolean existsByCode(String code);
    Optional<Specialty> findByCode(String code);
}
