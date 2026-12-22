package com.healthcare.provider.controller;

import com.healthcare.provider.client.EvaluationClient;
import com.healthcare.provider.dto.*;
import com.healthcare.provider.model.Provider;
import com.healthcare.provider.model.ProviderCategory;
import com.healthcare.provider.model.ProviderStatus;
import com.healthcare.provider.model.VerificationStatus;
import com.healthcare.provider.service.AgreementService;
import com.healthcare.provider.service.ProviderService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/providers")
@RequiredArgsConstructor
public class ProviderController {
    private final ProviderService providerService;
    private final AgreementService agreementService;
    private final EvaluationClient evaluationClient;

    @PostMapping
    public ResponseEntity<Provider> create(@Valid @RequestBody CreateProviderRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(providerService.create(request));
    }

    @GetMapping
    public List<Provider> findAll(
            @RequestParam(required = false) ProviderCategory category,
            @RequestParam(required = false) ProviderStatus status,
            @RequestParam(required = false) String name) {
        return providerService.findAll(category, status, name);
    }

    @GetMapping("/{providerId}")
    public Provider getById(@PathVariable String providerId) {
        return providerService.getById(providerId);
    }

    @PutMapping("/{providerId}")
    public Provider update(@PathVariable String providerId,
                           @Valid @RequestBody UpdateProviderRequest request) {
        return providerService.update(providerId, request);
    }

    @PatchMapping("/{providerId}/status")
    public Provider changeStatus(@PathVariable String providerId,
                                 @RequestParam ProviderStatus status) {
        return providerService.changeStatus(providerId, status);
    }

    @PostMapping("/{providerId}/locations")
    public ResponseEntity<Provider> addLocation(@PathVariable String providerId,
                                                @Valid @RequestBody LocationRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(providerService.addLocation(providerId, request));
    }

    @PostMapping("/{providerId}/specialties/{specialtyId}")
    public Provider addSpecialty(@PathVariable String providerId, @PathVariable String specialtyId) {
        return providerService.addSpecialty(providerId, specialtyId);
    }

    @DeleteMapping("/{providerId}/specialties/{specialtyId}")
    public Provider removeSpecialty(@PathVariable String providerId, @PathVariable String specialtyId) {
        return providerService.removeSpecialty(providerId, specialtyId);
    }

    @PostMapping("/{providerId}/services")
    public ResponseEntity<Provider> addService(@PathVariable String providerId,
                                               @Valid @RequestBody OfferedServiceRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(providerService.addOfferedService(providerId, request));
    }

    @PostMapping("/{providerId}/documents")
    public ResponseEntity<Provider> addDocument(@PathVariable String providerId,
                                                @Valid @RequestBody ProviderDocumentRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(providerService.addDocument(providerId, request));
    }

    @PatchMapping("/{providerId}/documents/{documentId}/verification")
    public Provider verifyDocument(@PathVariable String providerId,
                                   @PathVariable String documentId,
                                   @Valid @RequestBody DocumentVerificationRequest request) {
        return providerService.verifyDocument(providerId, documentId,
                request.status(), request.rejectionReason());
    }

    @GetMapping("/{providerId}/agreements")
    public List<com.healthcare.provider.model.NetworkAgreement> getAgreements(@PathVariable String providerId) {
        return agreementService.findByProvider(providerId);
    }

    @GetMapping("/{providerId}/summary")
    public ProviderSummary summary(@PathVariable String providerId) {
        Provider p = providerService.getById(providerId);
        return new ProviderSummary(p.getId(), p.getDisplayName(), p.getCategory(),
                p.getStatus(), p.getStatus() == ProviderStatus.ACTIVE);
    }


    @GetMapping("/{providerId}/profile")
    public Map<String, Object> profile(@PathVariable String providerId) {
        Provider provider = providerService.getById(providerId);
        RatingSummary rating;
        try {
            rating = evaluationClient.getSummary(providerId);
        } catch (Exception e) {
            rating = null; // Evaluation Service tw ma yekhdemch: el profil yetla3 bidoun note
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("provider", provider);
        body.put("rating", rating);
        return body;
    }
    @GetMapping("/{providerId}/network-check")
    public NetworkCheck networkCheck(@PathVariable String providerId,
                                     @RequestParam String insurerId) {
        return agreementService.checkNetwork(providerId, insurerId);
    }
}
