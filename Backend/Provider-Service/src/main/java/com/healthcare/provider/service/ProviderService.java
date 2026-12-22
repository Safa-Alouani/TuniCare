package com.healthcare.provider.service;

import com.healthcare.provider.dto.CreateProviderRequest;
import com.healthcare.provider.dto.LocationRequest;
import com.healthcare.provider.dto.OfferedServiceRequest;
import com.healthcare.provider.dto.ProviderDocumentRequest;
import com.healthcare.provider.dto.UpdateProviderRequest;
import com.healthcare.provider.exception.BadRequestException;
import com.healthcare.provider.exception.ResourceNotFoundException;
import com.healthcare.provider.model.*;
import com.healthcare.provider.repository.HealthcareServiceRepository;
import com.healthcare.provider.repository.ProviderRepository;
import com.healthcare.provider.repository.SpecialtyRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ProviderService {
    private final ProviderRepository providerRepository;
    private final SpecialtyRepository specialtyRepository;
    private final HealthcareServiceRepository healthcareServiceRepository;

    public Provider create(CreateProviderRequest request) {
        if (providerRepository.existsByProviderCode(request.providerCode())) {
            throw new BadRequestException("Provider code already exists.");
        }

        validateProfile(request);

        Provider provider = new Provider();
        provider.setProviderCode(request.providerCode().trim());
        provider.setKind(request.kind());
        provider.setCategory(request.category());
        provider.setDisplayName(request.displayName().trim());
        provider.setEmail(request.email());
        provider.setPhone(request.phone().trim());
        provider.setStatus(ProviderStatus.PENDING);
        provider.setLocations(new java.util.ArrayList<>());
        provider.setSpecialtyIds(new java.util.HashSet<>());
        provider.setOfferedServices(new java.util.ArrayList<>());
        provider.setDocuments(new java.util.ArrayList<>());

        if (request.professionalProfile() != null) {
            var profile = request.professionalProfile();
            provider.setProfessionalProfile(new Provider.ProfessionalProfile(
                    profile.firstName().trim(), profile.lastName().trim(), profile.licenseNumber().trim()));
        }
        if (request.organizationProfile() != null) {
            var profile = request.organizationProfile();
            provider.setOrganizationProfile(new Provider.OrganizationProfile(
                    profile.legalName().trim(), profile.registrationNumber().trim(), profile.taxNumber()));
        }

        provider.setCreatedAt(LocalDateTime.now());
        provider.setUpdatedAt(LocalDateTime.now());
        return providerRepository.save(provider);
    }

    private void validateProfile(CreateProviderRequest request) {
        if (request.kind() == ProviderKind.INDIVIDUAL) {
            if (request.professionalProfile() == null || request.organizationProfile() != null) {
                throw new BadRequestException(
                        "INDIVIDUAL provider requires professionalProfile and must not have organizationProfile.");
            }
        } else if (request.kind() == ProviderKind.ORGANIZATION) {
            if (request.organizationProfile() == null || request.professionalProfile() != null) {
                throw new BadRequestException(
                        "ORGANIZATION provider requires organizationProfile and must not have professionalProfile.");
            }
        }

        if (request.kind() == ProviderKind.INDIVIDUAL
                && !List.of(ProviderCategory.DOCTOR, ProviderCategory.NURSE, ProviderCategory.OTHER)
                .contains(request.category())) {
            throw new BadRequestException("This category is not valid for an individual provider.");
        }
        if (request.kind() == ProviderKind.ORGANIZATION
                && List.of(ProviderCategory.DOCTOR, ProviderCategory.NURSE).contains(request.category())) {
            throw new BadRequestException("This category is not valid for an organization provider.");
        }
    }

    public List<Provider> findAll(ProviderCategory category, ProviderStatus status, String name) {
        if (name != null && !name.isBlank()) {
            return providerRepository.findByDisplayNameContainingIgnoreCase(name.trim());
        }
        if (category != null && status != null) {
            return providerRepository.findByCategoryAndStatus(category, status);
        }
        if (category != null) return providerRepository.findByCategory(category);
        if (status != null) return providerRepository.findByStatus(status);
        return providerRepository.findAll();
    }

    public Provider getById(String id) {
        return providerRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Provider not found: " + id));
    }

    public Provider update(String id, UpdateProviderRequest request) {
        Provider provider = getById(id);
        if (request.displayName() != null && !request.displayName().isBlank()) {
            provider.setDisplayName(request.displayName().trim());
        }
        if (request.email() != null) provider.setEmail(request.email());
        if (request.phone() != null && !request.phone().isBlank()) provider.setPhone(request.phone().trim());
        provider.setUpdatedAt(LocalDateTime.now());
        return providerRepository.save(provider);
    }

    public Provider changeStatus(String id, ProviderStatus status) {
        Provider provider = getById(id);
        if (status == null) throw new BadRequestException("Status is required.");
        if (status == ProviderStatus.ACTIVE) {
            boolean hasDocuments = provider.getDocuments() != null && !provider.getDocuments().isEmpty();
            boolean allVerified = hasDocuments && provider.getDocuments().stream()
                    .allMatch(document -> document.getVerificationStatus() == VerificationStatus.VERIFIED);
            if (!allVerified) {
                throw new BadRequestException(
                        "Provider cannot be activated until at least one document is uploaded and all documents are verified.");
            }
        }
        provider.setStatus(status);
        provider.setUpdatedAt(LocalDateTime.now());
        return providerRepository.save(provider);
    }

    public Provider addLocation(String providerId, LocationRequest request) {
        Provider provider = getById(providerId);
        if (request.latitude() != null && (request.latitude() < -90 || request.latitude() > 90)) {
            throw new BadRequestException("Latitude must be between -90 and 90.");
        }
        if (request.longitude() != null && (request.longitude() < -180 || request.longitude() > 180)) {
            throw new BadRequestException("Longitude must be between -180 and 180.");
        }
        if (request.main()) {
            provider.getLocations().forEach(location -> location.setMain(false));
        }
        boolean isFirstLocation = provider.getLocations().isEmpty();
        Provider.ProviderLocation location = new Provider.ProviderLocation(
                UUID.randomUUID().toString(), request.name().trim(), request.address().trim(),
                request.city().trim(), request.country().trim(), request.latitude(), request.longitude(),
                request.main() || isFirstLocation, request.active());
        provider.getLocations().add(location);
        provider.setUpdatedAt(LocalDateTime.now());
        providerRepository.save(provider);
        return provider;
    }

    public Provider addSpecialty(String providerId, String specialtyId) {
        Provider provider = getById(providerId);
        Specialty specialty = specialtyRepository.findById(specialtyId)
                .orElseThrow(() -> new ResourceNotFoundException("Specialty not found: " + specialtyId));
        if (!specialty.isActive()) throw new BadRequestException("Specialty is inactive.");
        provider.getSpecialtyIds().add(specialty.getId());
        provider.setUpdatedAt(LocalDateTime.now());
        return providerRepository.save(provider);
    }

    public Provider removeSpecialty(String providerId, String specialtyId) {
        Provider provider = getById(providerId);
        provider.getSpecialtyIds().remove(specialtyId);
        provider.setUpdatedAt(LocalDateTime.now());
        return providerRepository.save(provider);
    }

    public Provider addOfferedService(String providerId, OfferedServiceRequest request) {
        Provider provider = getById(providerId);
        HealthcareService service = healthcareServiceRepository.findById(request.healthcareServiceId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Healthcare service not found: " + request.healthcareServiceId()));
        if (!service.isActive()) throw new BadRequestException("Healthcare service is inactive.");
        boolean locationExists = provider.getLocations().stream()
                .anyMatch(location -> location.getId().equals(request.locationId()) && location.isActive());
        if (!locationExists) throw new BadRequestException("Active provider location was not found.");

        boolean alreadyAdded = provider.getOfferedServices().stream().anyMatch(offered ->
                offered.getHealthcareServiceId().equals(request.healthcareServiceId())
                        && offered.getLocationId().equals(request.locationId()));
        if (alreadyAdded) throw new BadRequestException("This service is already linked to this location.");

        provider.getOfferedServices().add(new Provider.ProviderOfferedService(
                UUID.randomUUID().toString(), service.getId(), request.locationId(),
                request.durationMinutes(), request.active()));
        provider.setUpdatedAt(LocalDateTime.now());
        return providerRepository.save(provider);
    }

    public Provider addDocument(String providerId, ProviderDocumentRequest request) {
        Provider provider = getById(providerId);
        if (request.issueDate() != null && request.expiryDate() != null
                && request.expiryDate().isBefore(request.issueDate())) {
            throw new BadRequestException("Document expiryDate cannot be before issueDate.");
        }
        provider.getDocuments().add(new Provider.ProviderDocument(
                UUID.randomUUID().toString(), request.documentType().trim(), request.storageKey().trim(),
                request.issueDate(), request.expiryDate(), VerificationStatus.PENDING, null));
        provider.setUpdatedAt(LocalDateTime.now());
        return providerRepository.save(provider);
    }

    public Provider verifyDocument(String providerId, String documentId,
                                   VerificationStatus status, String rejectionReason) {
        Provider provider = getById(providerId);
        Provider.ProviderDocument document = provider.getDocuments().stream()
                .filter(item -> item.getId().equals(documentId))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Provider document not found: " + documentId));
        if (status == VerificationStatus.REJECTED
                && (rejectionReason == null || rejectionReason.isBlank())) {
            throw new BadRequestException("A rejection reason is required when rejecting a document.");
        }
        document.setVerificationStatus(status);
        document.setRejectionReason(status == VerificationStatus.REJECTED ? rejectionReason.trim() : null);
        provider.setUpdatedAt(LocalDateTime.now());
        return providerRepository.save(provider);
    }
}
