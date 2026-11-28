package com.tunicare.evaluation_service.controller;

import com.tunicare.evaluation_service.dto.EvaluationRequest;
import com.tunicare.evaluation_service.dto.EvaluationResponse;
import com.tunicare.evaluation_service.service.EvaluationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/evaluations")
@CrossOrigin(origins = "*")
@Tag(name = "Évaluations", description = "API de gestion des évaluations et des avis des médecins / prestataires")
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
    @Operation(summary = "Ajouter une évaluation", description = "Crée une nouvelle évaluation pour un médecin et enregistre la note et le commentaire dans Firestore.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "201", description = "Évaluation créée avec succès"),
            @ApiResponse(responseCode = "400", description = "Données invalides (note non comprise entre 1 et 5)")
    })
    @PostMapping
    public ResponseEntity<EvaluationResponse> createEvaluation(@Valid @RequestBody EvaluationRequest request) {
        EvaluationResponse response = evaluationService.createEvaluation(request);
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
    @GetMapping("/provider/{id}")
    public ResponseEntity<List<EvaluationResponse>> getEvaluationsByProviderId(@PathVariable("id") String providerId) {
        List<EvaluationResponse> responses = evaluationService.getEvaluationsByProviderId(providerId);
        return ResponseEntity.ok(responses);
    }

    /**
     * Modifier une evaluation
     * PUT /api/evaluations/{id}
     */
    @Operation(summary = "Modifier une évaluation", description = "Met à jour la note ou le commentaire d'une évaluation existante.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Évaluation mise à jour avec succès"),
            @ApiResponse(responseCode = "404", description = "Évaluation introuvable")
    })
    @PutMapping("/{id}")
    public ResponseEntity<EvaluationResponse> updateEvaluation(@PathVariable("id") String id,
                                                               @RequestBody EvaluationRequest request) {
        EvaluationResponse response = evaluationService.updateEvaluation(id, request);
        return ResponseEntity.ok(response);
    }

    /**
     * Supprimer une evaluation
     * DELETE /api/evaluations/{id}
     */
    @Operation(summary = "Supprimer une évaluation", description = "Supprime définitivement une évaluation de la base de données.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "204", description = "Évaluation supprimée avec succès"),
            @ApiResponse(responseCode = "404", description = "Évaluation introuvable")
    })
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteEvaluation(@PathVariable("id") String id) {
        evaluationService.deleteEvaluation(id);
        return ResponseEntity.noContent().build();
    }

    /**
     * Calculer la moyenne des evaluations d'un medecin
     * GET /api/evaluations/provider/{id}/average
     */
    @Operation(summary = "Calculer la note moyenne d'un médecin", description = "Calcule et retourne la moyenne arithmétique arrondie ainsi que le total des avis reçus.")
    @GetMapping("/provider/{id}/average")
    public ResponseEntity<Map<String, Object>> getAverageRating(@PathVariable("id") String providerId) {
        Map<String, Object> result = evaluationService.calculateAverageRating(providerId);
        return ResponseEntity.ok(result);
    }
}
