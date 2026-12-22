package com.healthcare.provider.dto;

import com.healthcare.provider.model.NetworkAgreement;

import java.time.LocalDate;
import java.util.List;

public record NetworkCheck(boolean inNetwork, String agreementNumber,
                           LocalDate validTo,
                           List<NetworkAgreement.AgreementTariff> tariffs) {}