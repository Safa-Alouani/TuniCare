package com.healthcare.provider.service;

import com.healthcare.provider.dto.CreateHealthcareServiceRequest;
import com.healthcare.provider.exception.BadRequestException;
import com.healthcare.provider.exception.ResourceNotFoundException;
import com.healthcare.provider.model.HealthcareService;
import com.healthcare.provider.repository.HealthcareServiceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class HealthcareCatalogService {
    private final HealthcareServiceRepository repository;

    public HealthcareService create(CreateHealthcareServiceRequest request) {
        if (repository.existsByCode(request.code())) {
            throw new BadRequestException("Healthcare service code already exists.");
        }
        return repository.save(new HealthcareService(null, request.code().trim(), request.name().trim(),
                request.description(), request.category().trim(), true));
    }

    public List<HealthcareService> findAll() {
        return repository.findAll();
    }

    public HealthcareService getById(String id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Healthcare service not found: " + id));
    }
}
