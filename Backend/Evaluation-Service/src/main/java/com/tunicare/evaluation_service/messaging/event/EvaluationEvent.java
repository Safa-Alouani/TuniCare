package com.tunicare.evaluation_service.messaging.event;

/**
 * Evenement publie apres la creation, la modification ou la suppression d'une evaluation.
 * averageRating et totalReviews sont les statistiques du prestataire apres l'operation.
 */
public record EvaluationEvent(
        String evaluationId,
        String appointmentId,
        String providerId,
        Integer rating,
        double averageRating,
        long totalReviews) {
}
