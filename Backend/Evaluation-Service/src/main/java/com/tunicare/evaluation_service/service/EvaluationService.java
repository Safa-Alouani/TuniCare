package com.tunicare.evaluation_service.service;

import com.tunicare.evaluation_service.client.AppointmentClient;
import com.tunicare.evaluation_service.dto.EvaluationRequest;
import com.tunicare.evaluation_service.dto.EvaluationResponse;
import com.tunicare.evaluation_service.messaging.EvaluationEventPublisher;
import com.tunicare.evaluation_service.messaging.event.EvaluationCreatedEvent;
import com.tunicare.evaluation_service.model.Evaluation;
import com.tunicare.evaluation_service.repository.EvaluationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Service
public class EvaluationService {

    private static final Logger logger = LoggerFactory.getLogger(EvaluationService.class);

    private final EvaluationRepository evaluationRepository;
    private final AppointmentClient appointmentClient;
    private final EvaluationEventPublisher evaluationEventPublisher;

    // Registre / Cache des eligibilites recues via RabbitMQ
    private final Map<String, String> eligibleAppointments = new ConcurrentHashMap<>();

    @Autowired
    public EvaluationService(EvaluationRepository evaluationRepository,
                             AppointmentClient appointmentClient,
                             EvaluationEventPublisher evaluationEventPublisher) {
        this.evaluationRepository = evaluationRepository;
        this.appointmentClient = appointmentClient;
        this.evaluationEventPublisher = evaluationEventPublisher;
    }

    /**
     * Enregistre l'eligibilite d'un patient recue depuis RabbitMQ (AppointmentCompletedEvent)
     */
    public void registerEligibility(String appointmentId, String patientId, String providerId) {
        eligibleAppointments.put(appointmentId, patientId != null ? patientId : "");
        logger.info("Eligibilite enregistree en memoire : appointmentId={}, patientId={}, providerId={}",
                appointmentId, patientId, providerId);
    }

    /**
     * Ajouter une evaluation (Mode autonome - sans dependance bloquante externe)
     */
    public EvaluationResponse createEvaluation(EvaluationRequest request) {
        // Generer un appointmentId automatique s'il n'est pas fourni
        String appointmentId = request.getAppointmentId();
        if (appointmentId == null || appointmentId.trim().isEmpty()) {
            appointmentId = "apt-" + UUID.randomUUID().toString().substring(0, 8);
        }

        String patientId = request.getPatientId();
        if (patientId == null || patientId.trim().isEmpty()) {
            patientId = "patient-1";
        }

        String providerId = request.getProviderId();
        if (providerId == null || providerId.trim().isEmpty()) {
            providerId = "provider-1";
        }

        // Verification optionnelle aupres de Appointment-Service sans blocage
        try {
            Optional<AppointmentClient.AppointmentDto> aptOpt = appointmentClient.getAppointmentById(appointmentId);
            if (aptOpt.isPresent()) {
                AppointmentClient.AppointmentDto appointment = aptOpt.get();
                if (appointment.getPatientId() != null) {
                    patientId = appointment.getPatientId();
                }
                if (appointment.getProviderId() != null) {
                    providerId = appointment.getProviderId();
                }
                logger.info("Rendez-vous confirme par Appointment-Service pour {}", appointmentId);
            }
        } catch (Exception e) {
            logger.info("Appointment-Service non connecte, fonctionnement en mode autonome : {}", e.getMessage());
        }

        // Enregistrer l'evaluation dans Firestore (ou fallback memoire)
        Date now = new Date();
        Evaluation evaluation = new Evaluation();
        evaluation.setAppointmentId(appointmentId);
        evaluation.setPatientId(patientId);
        evaluation.setProviderId(providerId);
        evaluation.setRating(request.getRating());
        evaluation.setComment(request.getComment());
        evaluation.setCreatedAt(now);
        evaluation.setUpdatedAt(now);

        Evaluation saved = evaluationRepository.save(evaluation);
        logger.info("Evaluation creee avec succes : ID={}, providerId={}, rating={}",
                saved.getId(), saved.getProviderId(), saved.getRating());

        // Publication securisee dans RabbitMQ (ne bloque jamais si RabbitMQ est hors ligne)
        try {
            EvaluationCreatedEvent event = new EvaluationCreatedEvent(
                    saved.getId(),
                    saved.getAppointmentId(),
                    saved.getProviderId(),
                    saved.getRating()
            );
            evaluationEventPublisher.publishEvaluationCreated(event);
        } catch (Exception e) {
            logger.warn("Publication RabbitMQ ignoree (mode autonome) : {}", e.getMessage());
        }

        return EvaluationResponse.fromEntity(saved);
    }

    /**
     * Afficher une evaluation par son identifiant
     */
    public EvaluationResponse getEvaluationById(String id) {
        Evaluation evaluation = evaluationRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Évaluation introuvable avec l'ID : " + id));
        return EvaluationResponse.fromEntity(evaluation);
    }

    /**
     * Afficher les evaluations d'un medecin
     */
    public List<EvaluationResponse> getEvaluationsByProviderId(String providerId) {
        List<Evaluation> evaluations = evaluationRepository.findByProviderId(providerId);
        return evaluations.stream()
                .map(EvaluationResponse::fromEntity)
                .collect(Collectors.toList());
    }

    /**
     * Modifier une evaluation
     */
    public EvaluationResponse updateEvaluation(String id, EvaluationRequest request) {
        Evaluation evaluation = evaluationRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Évaluation introuvable avec l'ID : " + id));

        if (request.getRating() != null) {
            evaluation.setRating(request.getRating());
        }
        if (request.getComment() != null) {
            evaluation.setComment(request.getComment());
        }
        evaluation.setUpdatedAt(new Date());

        Evaluation updated = evaluationRepository.save(evaluation);
        logger.info("Evaluation modifiee avec succes : ID={}", id);
        return EvaluationResponse.fromEntity(updated);
    }

    /**
     * Supprimer une evaluation
     */
    public void deleteEvaluation(String id) {
        if (!evaluationRepository.existsById(id)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Évaluation introuvable avec l'ID : " + id);
        }
        evaluationRepository.deleteById(id);
        logger.info("Evaluation supprimee avec succes : ID={}", id);
    }

    /**
     * Calculer la moyenne des evaluations d'un medecin
     */
    public Map<String, Object> calculateAverageRating(String providerId) {
        List<Evaluation> evaluations = evaluationRepository.findByProviderId(providerId);

        double average = 0.0;
        int total = evaluations.size();

        if (total > 0) {
            double sum = evaluations.stream()
                    .filter(e -> e.getRating() != null)
                    .mapToInt(Evaluation::getRating)
                    .sum();
            long count = evaluations.stream().filter(e -> e.getRating() != null).count();
            if (count > 0) {
                average = Math.round((sum / count) * 10.0) / 10.0;
            }
        }

        Map<String, Object> response = new HashMap<>();
        response.put("providerId", providerId);
        response.put("averageRating", average);
        response.put("totalEvaluations", total);
        return response;
    }
}
