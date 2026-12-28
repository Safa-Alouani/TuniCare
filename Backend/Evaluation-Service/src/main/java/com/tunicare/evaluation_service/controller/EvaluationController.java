package com.tunicare.evaluation_service.controller;

import com.tunicare.evaluation_service.dto.EvaluationRequest;
import com.tunicare.evaluation_service.dto.EvaluationResponse;
import com.tunicare.evaluation_service.dto.EvaluationUpdateRequest;
import com.tunicare.evaluation_service.messaging.event.AppointmentCompletedEvent;
import com.tunicare.evaluation_service.service.EvaluationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@Tag(name = "Évaluations", description = "API de gestion des évaluations et des avis des médecins / prestataires")
@RequestMapping("/api/evaluations")
public class EvaluationController {

    private final EvaluationService evaluationService;

    @Autowired
    public EvaluationController(EvaluationService evaluationService) {
        this.evaluationService = evaluationService;
    }

    /**
     * Ajouter une evaluation
     * POST /api/evaluations
     */
    @Operation(summary = "Ajouter une évaluation", description = "Vérifie le patient, le rendez-vous et le professionnel, puis enregistre la note et le commentaire dans Firestore.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "201", description = "Évaluation créée avec succès"),
            @ApiResponse(responseCode = "400", description = "Données invalides (note non comprise entre 1 et 5)"),
            @ApiResponse(responseCode = "401", description = "Token absent ou invalide"),
            @ApiResponse(responseCode = "403", description = "Patient non autorisé pour ce rendez-vous"),
            @ApiResponse(responseCode = "404", description = "Rendez-vous ou professionnel introuvable"),
            @ApiResponse(responseCode = "409", description = "Professionnel ou rendez-vous déjà évalué"),
            @ApiResponse(responseCode = "503", description = "Service nécessaire à la vérification indisponible")
    })
    @SecurityRequirement(name = "bearerAuth")
    @PostMapping
    public ResponseEntity<EvaluationResponse> createEvaluation(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @Valid @RequestBody EvaluationRequest request) {
        EvaluationResponse response = evaluationService.createEvaluation(authorization, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    /**
     * Afficher une evaluation par son identifiant
     * GET /api/evaluations/{id}
     */
    @Operation(summary = "Afficher une évaluation", description = "Récupère les détails d'une évaluation par son identifiant unique.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Évaluation trouvée"),
            @ApiResponse(responseCode = "404", description = "Évaluation introuvable")
    })
    @GetMapping("/{id}")
    public ResponseEntity<EvaluationResponse> getEvaluationById(@PathVariable("id") String id) {
        EvaluationResponse response = evaluationService.getEvaluationById(id);
        return ResponseEntity.ok(response);
    }

    /**
     * Afficher les evaluations d'un medecin / prestataire
     * GET /api/evaluations/provider/{id}
     */
    @Operation(summary = "Afficher les évaluations d'un médecin", description = "Récupère toutes les évaluations associées à un prestataire de santé donné.")
    @ApiResponse(responseCode = "200", description = "Liste des avis, vide si aucun")
    @GetMapping("/provider/{id}")
    public ResponseEntity<List<EvaluationResponse>> getEvaluationsByProviderId(@PathVariable("id") String providerId) {
        List<EvaluationResponse> responses = evaluationService.getEvaluationsByProviderId(providerId);
        return ResponseEntity.ok(responses);
    }

    /**
     * Rendez-vous termines que le patient connecte peut encore evaluer
     * GET /api/evaluations/pending
     */
    @Operation(summary = "Rendez-vous à évaluer", description = "Récupère les rendez-vous terminés de l'utilisateur connecté qui n'ont pas encore d'avis.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Rendez-vous à évaluer"),
            @ApiResponse(responseCode = "401", description = "Token absent ou invalide"),
            @ApiResponse(responseCode = "403", description = "Réservé aux patients")
    })
    @SecurityRequirement(name = "bearerAuth")
    @GetMapping("/pending")
    public ResponseEntity<List<AppointmentCompletedEvent>> getPendingAppointments(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        return ResponseEntity.ok(evaluationService.getPendingAppointments(authorization));
    }

    /**
     * Consulter ses propres avis
     * GET /api/evaluations/user/{userId}
     */
    @Operation(summary = "Consulter ses propres avis", description = "Récupère les évaluations de l'utilisateur connecté.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Avis de l'utilisateur"),
            @ApiResponse(responseCode = "401", description = "Token absent ou invalide"),
            @ApiResponse(responseCode = "403", description = "Avis d'un autre utilisateur")
    })
    @SecurityRequirement(name = "bearerAuth")
    @GetMapping("/user/{userId}")
    public ResponseEntity<List<EvaluationResponse>> getEvaluationsByUserId(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable("userId") String userId) {
        return ResponseEntity.ok(evaluationService.getEvaluationsByUserId(authorization, userId));
    }

    /**
     * Modifier une evaluation (auteur uniquement)
     * PUT /api/evaluations/{id}
     */
    @Operation(summary = "Modifier une évaluation", description = "Met à jour la note ou le commentaire d'une évaluation existante.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Évaluation mise à jour avec succès"),
            @ApiResponse(responseCode = "400", description = "Note ou commentaire invalide"),
            @ApiResponse(responseCode = "401", description = "Token absent ou invalide"),
            @ApiResponse(responseCode = "403", description = "Réservé à l'auteur de l'avis"),
            @ApiResponse(responseCode = "404", description = "Évaluation introuvable")
    })
    @SecurityRequirement(name = "bearerAuth")
    @PutMapping("/{id}")
    public ResponseEntity<EvaluationResponse> updateEvaluation(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable("id") String id,
            @Valid @RequestBody EvaluationUpdateRequest request) {
        EvaluationResponse response = evaluationService.updateEvaluation(authorization, id, request);
        return ResponseEntity.ok(response);
    }

    /**
     * Supprimer une evaluation (auteur uniquement)
     * DELETE /api/evaluations/{id}
     */
    @Operation(summary = "Supprimer une évaluation", description = "Supprime définitivement une évaluation de la base de données.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "204", description = "Évaluation supprimée avec succès"),
            @ApiResponse(responseCode = "401", description = "Token absent ou invalide"),
            @ApiResponse(responseCode = "403", description = "Réservé à l'auteur de l'avis"),
            @ApiResponse(responseCode = "404", description = "Évaluation introuvable")
    })
    @SecurityRequirement(name = "bearerAuth")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteEvaluation(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable("id") String id) {
        evaluationService.deleteEvaluation(authorization, id);
        return ResponseEntity.noContent().build();
    }

    /**
     * Calculer la moyenne des evaluations d'un medecin
     * GET /api/evaluations/provider/{id}/rating
     * /summary est le chemin appele par Provider-Service ; /average est conserve pour compatibilite.
     */
    @Operation(summary = "Calculer la note moyenne d'un médecin", description = "Calcule et retourne la moyenne arithmétique arrondie ainsi que le total des avis reçus.")
    @ApiResponse(responseCode = "200", description = "Note moyenne et nombre d'avis")
    @GetMapping({"/provider/{id}/rating", "/provider/{id}/summary", "/provider/{id}/average"})
    public ResponseEntity<Map<String, Object>> getAverageRating(@PathVariable("id") String providerId) {
        Map<String, Object> result = evaluationService.calculateAverageRating(providerId);
        return ResponseEntity.ok(result);
    }
}
