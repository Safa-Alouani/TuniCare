package com.healthcare.provider.controller;

import com.healthcare.provider.dto.CreateAgreementRequest;
import com.healthcare.provider.model.AgreementStatus;
import com.healthcare.provider.model.NetworkAgreement;
import com.healthcare.provider.service.AgreementService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/agreements")
@RequiredArgsConstructor
public class AgreementController {
    private final AgreementService service;

    @PostMapping
    public ResponseEntity<NetworkAgreement> create(@Valid @RequestBody CreateAgreementRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(request));
    }

    @GetMapping("/{id}")
    public NetworkAgreement getById(@PathVariable String id) {
        return service.getById(id);
    }

    @PatchMapping("/{id}/status")
    public NetworkAgreement changeStatus(@PathVariable String id,
                                         @RequestParam AgreementStatus status) {
        return service.changeStatus(id, status);
    }
}
