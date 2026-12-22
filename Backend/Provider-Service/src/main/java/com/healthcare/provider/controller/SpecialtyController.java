package com.healthcare.provider.controller;

import com.healthcare.provider.dto.CreateSpecialtyRequest;
import com.healthcare.provider.model.Specialty;
import com.healthcare.provider.service.SpecialtyService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/specialties")
@RequiredArgsConstructor
public class SpecialtyController {
    private final SpecialtyService service;

    @PostMapping
    public ResponseEntity<Specialty> create(@Valid @RequestBody CreateSpecialtyRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(request));
    }

    @GetMapping
    public List<Specialty> findAll() {
        return service.findAll();
    }

    @GetMapping("/{id}")
    public Specialty getById(@PathVariable String id) {
        return service.getById(id);
    }
}
