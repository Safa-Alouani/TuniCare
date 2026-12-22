package com.healthcare.provider.service;

import com.healthcare.provider.dto.CreateSpecialtyRequest;
import com.healthcare.provider.exception.BadRequestException;
import com.healthcare.provider.exception.ResourceNotFoundException;
import com.healthcare.provider.model.Specialty;
import com.healthcare.provider.repository.SpecialtyRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class SpecialtyService {
    private final SpecialtyRepository repository;

    public Specialty create(CreateSpecialtyRequest request) {
        if (repository.existsByCode(request.code())) {
            throw new BadRequestException("Specialty code already exists.");
        }
        return repository.save(new Specialty(null, request.code().trim(), request.name().trim(),
                request.description(), true));
    }

    public List<Specialty> findAll() {
        return repository.findAll();
    }

    public Specialty getById(String id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Specialty not found: " + id));
    }
}
