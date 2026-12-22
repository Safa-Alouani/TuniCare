package com.healthcare.provider.service;

import com.healthcare.provider.dto.CreateAffiliationRequest;
import com.healthcare.provider.exception.BadRequestException;
import com.healthcare.provider.exception.ResourceNotFoundException;
import com.healthcare.provider.model.Provider;
import com.healthcare.provider.model.ProviderAffiliation;
import com.healthcare.provider.model.ProviderKind;
import com.healthcare.provider.repository.ProviderAffiliationRepository;
import com.healthcare.provider.repository.ProviderRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class AffiliationService {
    private final ProviderAffiliationRepository affiliationRepository;
    private final ProviderRepository providerRepository;

    public ProviderAffiliation create(CreateAffiliationRequest request) {
        Provider professional = providerRepository.findById(request.professionalProviderId())
                .orElseThrow(() -> new ResourceNotFoundException("Professional provider not found."));
        Provider facility = providerRepository.findById(request.facilityProviderId())
                .orElseThrow(() -> new ResourceNotFoundException("Facility provider not found."));

        if (professional.getKind() != ProviderKind.INDIVIDUAL) {
            throw new BadRequestException("professionalProviderId must refer to an INDIVIDUAL provider.");
        }
        if (facility.getKind() != ProviderKind.ORGANIZATION) {
            throw new BadRequestException("facilityProviderId must refer to an ORGANIZATION provider.");
        }
        if (request.endDate() != null && request.endDate().isBefore(request.startDate())) {
            throw new BadRequestException("Affiliation endDate cannot be before startDate.");
        }

        ProviderAffiliation affiliation = new ProviderAffiliation();
        affiliation.setProfessionalProviderId(request.professionalProviderId());
        affiliation.setFacilityProviderId(request.facilityProviderId());
        affiliation.setRole(request.role().trim());
        affiliation.setStartDate(request.startDate());
        affiliation.setEndDate(request.endDate());
        affiliation.setActive(true);
        return affiliationRepository.save(affiliation);
    }

    public List<ProviderAffiliation> findByProfessional(String providerId) {
        return affiliationRepository.findByProfessionalProviderId(providerId);
    }

    public List<ProviderAffiliation> findByFacility(String providerId) {
        return affiliationRepository.findByFacilityProviderId(providerId);
    }
}
