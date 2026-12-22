package com.healthcare.provider.service;

import com.healthcare.provider.client.CoverageClient;
import com.healthcare.provider.dto.AgreementTariffRequest;
import com.healthcare.provider.dto.CreateAgreementRequest;
import com.healthcare.provider.dto.InsurerDto;
import com.healthcare.provider.dto.NetworkCheck;
import com.healthcare.provider.exception.BadRequestException;
import com.healthcare.provider.exception.ResourceNotFoundException;
import com.healthcare.provider.exception.ServiceUnavailableException;
import com.healthcare.provider.model.AgreementStatus;
import com.healthcare.provider.model.NetworkAgreement;
import com.healthcare.provider.repository.HealthcareServiceRepository;
import com.healthcare.provider.repository.NetworkAgreementRepository;
import com.healthcare.provider.repository.ProviderRepository;
import feign.FeignException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AgreementService {
    private final NetworkAgreementRepository agreementRepository;
    private final ProviderRepository providerRepository;
    private final HealthcareServiceRepository healthcareServiceRepository;
    private final CoverageClient coverageClient;

    public NetworkAgreement create(CreateAgreementRequest request) {
        if (!providerRepository.existsById(request.providerId())) {
            throw new ResourceNotFoundException("Provider not found: " + request.providerId());
        }
        if (agreementRepository.existsByAgreementNumber(request.agreementNumber())) {
            throw new BadRequestException("Agreement number already exists.");
        }
        if (request.validTo().isBefore(request.validFrom())) {
            throw new BadRequestException("Agreement validTo cannot be before validFrom.");
        }
        validateInsurer(request.insurerId());
        List<NetworkAgreement.AgreementTariff> tariffs = request.tariffs().stream()
                .map(this::toTariff)
                .toList();

        NetworkAgreement agreement = new NetworkAgreement();
        agreement.setProviderId(request.providerId());
        // insurerId is an external identifier owned by Insurance Service.
        agreement.setInsurerId(request.insurerId());
        agreement.setAgreementNumber(request.agreementNumber().trim());
        agreement.setStatus(AgreementStatus.DRAFT);
        agreement.setValidFrom(request.validFrom());
        agreement.setValidTo(request.validTo());
        agreement.setTariffs(tariffs);
        agreement.setCreatedAt(LocalDateTime.now());
        agreement.setUpdatedAt(LocalDateTime.now());
        return agreementRepository.save(agreement);
    }

    private NetworkAgreement.AgreementTariff toTariff(AgreementTariffRequest request) {
        var service = healthcareServiceRepository.findById(request.healthcareServiceId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Healthcare service not found: " + request.healthcareServiceId()));
        if (!service.isActive()) throw new BadRequestException("Cannot add tariff for an inactive service.");
        return new NetworkAgreement.AgreementTariff(
                request.healthcareServiceId(), request.agreedAmount(), request.currency().trim().toUpperCase());
    }

    public List<NetworkAgreement> findByProvider(String providerId) {
        if (!providerRepository.existsById(providerId)) {
            throw new ResourceNotFoundException("Provider not found: " + providerId);
        }
        return agreementRepository.findByProviderId(providerId);
    }

    public NetworkAgreement getById(String id) {
        return agreementRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Agreement not found: " + id));
    }

    public NetworkAgreement changeStatus(String id, AgreementStatus status) {
        NetworkAgreement agreement = getById(id);
        if (status == null) throw new BadRequestException("Agreement status is required.");
        if (status == AgreementStatus.ACTIVE) {
            var provider = providerRepository.findById(agreement.getProviderId())
                    .orElseThrow(() -> new ResourceNotFoundException("Provider not found: " + agreement.getProviderId()));
            if (provider.getStatus() != com.healthcare.provider.model.ProviderStatus.ACTIVE) {
                throw new BadRequestException("Provider must be ACTIVE before its agreement can be activated.");
            }
            if (agreement.getValidFrom().isAfter(java.time.LocalDate.now())
                    || agreement.getValidTo().isBefore(java.time.LocalDate.now())) {
                throw new BadRequestException("Only an agreement valid today can be activated.");
            }
        }
        agreement.setStatus(status);
        agreement.setUpdatedAt(LocalDateTime.now());
        return agreementRepository.save(agreement);
    }

    public NetworkCheck checkNetwork(String providerId, String insurerId) {
        if (!providerRepository.existsById(providerId)) {
            throw new ResourceNotFoundException("Provider not found: " + providerId);
        }
        LocalDate today = LocalDate.now();
        return agreementRepository
                .findByProviderIdAndInsurerIdAndStatus(providerId, insurerId, AgreementStatus.ACTIVE)
                .stream()
                .filter(a -> !a.getValidFrom().isAfter(today) && !a.getValidTo().isBefore(today))
                .findFirst()
                .map(a -> new NetworkCheck(true, a.getAgreementNumber(), a.getValidTo(), a.getTariffs()))
                .orElse(new NetworkCheck(false, null, null, List.of()));
    }
    private void validateInsurer(String insurerId) {
        try {
            InsurerDto insurer = coverageClient.getInsurer(insurerId);
            if (!insurer.active()) {
                throw new BadRequestException("Insurer is not active: " + insurerId);
            }
        } catch (FeignException.NotFound e) {
            throw new BadRequestException("Insurer not found: " + insurerId);
        } catch (FeignException e) {
            throw new ServiceUnavailableException("Coverage Service is unavailable, try again later.");
        }
    }
}
