package com.tunicare.evaluation_service.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/**
 * Champs modifiables d'une evaluation. Un champ absent garde sa valeur actuelle.
 */
public record EvaluationUpdateRequest(
        @Min(value = 1, message = "La note minimale est 1")
        @Max(value = 5, message = "La note maximale est 5")
        Integer rating,
        String comment) {
}
