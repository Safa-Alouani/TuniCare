package com.healthcare.provider.controller;

import com.healthcare.provider.dto.CreateAffiliationRequest;
import com.healthcare.provider.model.ProviderAffiliation;
import com.healthcare.provider.service.AffiliationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/affiliations")
@RequiredArgsConstructor
public class AffiliationController {
    private final AffiliationService service;

    @PostMapping
    public ResponseEntity<ProviderAffiliation> create(@Valid @RequestBody CreateAffiliationRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(request));
    }

    @GetMapping("/professional/{providerId}")
    public List<ProviderAffiliation> findByProfessional(@PathVariable String providerId) {
        return service.findByProfessional(providerId);
    }

    @GetMapping("/facility/{providerId}")
    public List<ProviderAffiliation> findByFacility(@PathVariable String providerId) {
        return service.findByFacility(providerId);
    }
}
