package com.healthcare.provider.controller;

import com.healthcare.provider.dto.CreateHealthcareServiceRequest;
import com.healthcare.provider.model.HealthcareService;
import com.healthcare.provider.service.HealthcareCatalogService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/healthcare-services")
@RequiredArgsConstructor
public class HealthcareServiceController {
    private final HealthcareCatalogService service;

    @PostMapping
    public ResponseEntity<HealthcareService> create(@Valid @RequestBody CreateHealthcareServiceRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(request));
    }

    @GetMapping
    public List<HealthcareService> findAll() {
        return service.findAll();
    }

    @GetMapping("/{id}")
    public HealthcareService getById(@PathVariable String id) {
        return service.getById(id);
    }
}
