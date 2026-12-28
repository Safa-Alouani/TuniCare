package com.tunicare.evaluation_service.service;

import com.tunicare.evaluation_service.client.AppointmentClient;
import com.tunicare.evaluation_service.client.ProviderClient;
import com.tunicare.evaluation_service.client.UserClient;
import com.tunicare.evaluation_service.dto.EvaluationRequest;
import com.tunicare.evaluation_service.dto.EvaluationResponse;
import com.tunicare.evaluation_service.dto.EvaluationUpdateRequest;
import com.tunicare.evaluation_service.messaging.EvaluationEventPublisher;
import com.tunicare.evaluation_service.messaging.event.AppointmentCompletedEvent;
import com.tunicare.evaluation_service.messaging.event.EvaluationEvent;
import com.tunicare.evaluation_service.model.Evaluation;
import com.tunicare.evaluation_service.repository.EligibleAppointmentRepository;
import com.tunicare.evaluation_service.repository.EvaluationRepository;
import com.tunicare.evaluation_service.security.CurrentUserService;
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
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class EvaluationService {

    private static final Logger logger = LoggerFactory.getLogger(EvaluationService.class);

    private final EvaluationRepository evaluationRepository;
    private final EligibleAppointmentRepository eligibleAppointments;
    private final CurrentUserService currentUserService;
    private final ProviderClient providerClient;
    private final AppointmentClient appointmentClient;
    private final EvaluationEventPublisher evaluationEventPublisher;

    @Autowired
    public EvaluationService(EvaluationRepository evaluationRepository,
                             EligibleAppointmentRepository eligibleAppointments,
                             CurrentUserService currentUserService,
                             ProviderClient providerClient,
                             AppointmentClient appointmentClient,
                             EvaluationEventPublisher evaluationEventPublisher) {
        this.evaluationRepository = evaluationRepository;
        this.eligibleAppointments = eligibleAppointments;
        this.currentUserService = currentUserService;
        this.providerClient = providerClient;
        this.appointmentClient = appointmentClient;
        this.evaluationEventPublisher = evaluationEventPublisher;
    }

    /**
     * Enregistre l'eligibilite d'un patient recue depuis RabbitMQ (AppointmentCompletedEvent)
     */
    public void registerEligibility(AppointmentCompletedEvent event) {
        eligibleAppointments.save(event);
    }

    /**
     * Etape 1 a 7 : Ajouter une evaluation
     */
    public EvaluationResponse createEvaluation(String authorization, EvaluationRequest request) {
        String appointmentId = request.getAppointmentId();
        if (appointmentId == null || appointmentId.trim().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "L'identifiant du rendez-vous est obligatoire.");
        }

        // 1. Verifier l'identite et le role du patient a partir de son jeton
        UserClient.UserDto user = currentUserService.getCurrentUser(authorization);
        if (!user.isPatient()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Seul un patient peut ajouter une évaluation.");
        }
        String patientId = user.id();

        // 2. Verifier que le rendez-vous est termine et appartient a ce patient
        AppointmentCompletedEvent appointment = findCompletedAppointment(appointmentId);
        if (!patientId.equals(appointment.getPatientId())
                || (!isBlank(request.getPatientId()) && !patientId.equals(request.getPatientId()))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Ce patient n'est pas autorisé à évaluer ce rendez-vous.");
        }
        String providerId = appointment.getProviderId();
        if (isBlank(providerId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Le rendez-vous n'a pas de professionnel de santé.");
        }
        if (!isBlank(request.getProviderId()) && !providerId.equals(request.getProviderId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Ce professionnel de santé ne correspond pas au rendez-vous.");
        }

        // 3. Verifier l'existence du professionnel avec Provider-Service
        providerClient.checkProviderExists(providerId);

        // 4. Un seul avis par rendez-vous et par professionnel de sante
        if (evaluationRepository.findByAppointmentId(appointmentId).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Une évaluation existe déjà pour ce rendez-vous (ID: " + appointmentId + ").");
        }
        if (evaluationRepository.findByPatientId(patientId).stream()
                .anyMatch(e -> providerId.equals(e.getProviderId()))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Vous avez déjà évalué ce professionnel de santé. Modifiez votre avis existant.");
        }

        // 5. Enregistrer l'evaluation dans Firestore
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
        logger.info("Evaluation enregistree avec succes : ID={}", saved.getId());

        // 6. Publier EvaluationCreated dans RabbitMQ
        evaluationEventPublisher.publishCreated(toEvent(saved));

        // 7. Retourner l'evaluation creee (le controleur retournera HTTP 201)
        return EvaluationResponse.fromEntity(saved);
    }

    /**
     * Interroge Appointment-Service ; s'il est indisponible, utilise l'evenement recu par RabbitMQ.
     */
    private AppointmentCompletedEvent findCompletedAppointment(String appointmentId) {
        try {
            AppointmentClient.AppointmentDto appointment = appointmentClient.getAppointmentById(appointmentId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                            "Rendez-vous introuvable auprès de Appointment-Service : " + appointmentId));
            if (!"COMPLETED".equalsIgnoreCase(appointment.getStatus())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Impossible d'évaluer un rendez-vous non terminé. Statut actuel : " + appointment.getStatus());
            }
            return new AppointmentCompletedEvent(appointmentId, appointment.getPatientId(), appointment.getProviderId());
        } catch (IllegalStateException e) {
            logger.warn("{} Verification de l'eligibilite RabbitMQ.", e.getMessage());
            return eligibleAppointments.findById(appointmentId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                            "Appointment-Service indisponible et aucun rendez-vous terminé connu pour : " + appointmentId));
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    /**
     * Charge une evaluation et verifie que l'utilisateur connecte en est l'auteur
     */
    private Evaluation findOwnEvaluation(String authorization, String id) {
        UserClient.UserDto user = currentUserService.getCurrentUser(authorization);
        Evaluation evaluation = evaluationRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Évaluation introuvable avec l'ID : " + id));
        if (!user.id().equals(evaluation.getPatientId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Seul l'auteur peut modifier ou supprimer cet avis.");
        }
        return evaluation;
    }

    private EvaluationEvent toEvent(Evaluation evaluation) {
        Map<String, Object> stats = calculateAverageRating(evaluation.getProviderId());
        return new EvaluationEvent(evaluation.getId(), evaluation.getAppointmentId(), evaluation.getProviderId(),
                evaluation.getRating(), (double) stats.get("averageRating"), (int) stats.get("totalReviews"));
    }

    /**
     * Afficher une evaluation par ID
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
     * Rendez-vous termines de l'utilisateur connecte (recus par RabbitMQ) dont le professionnel n'est pas encore evalue
     */
    public List<AppointmentCompletedEvent> getPendingAppointments(String authorization) {
        String patientId = currentUserService.getCurrentUser(authorization).id();
        Set<String> evaluatedProviders = evaluationRepository.findByPatientId(patientId).stream()
                .map(Evaluation::getProviderId)
                .collect(Collectors.toSet());
        return eligibleAppointments.findByPatientId(patientId).stream()
                .filter(a -> !isBlank(a.getProviderId()))
                .filter(a -> !evaluatedProviders.contains(a.getProviderId()))
                .toList();
    }

    /**
     * Afficher les evaluations de l'utilisateur connecte
     */
    public List<EvaluationResponse> getEvaluationsByUserId(String authorization, String userId) {
        if (!currentUserService.getCurrentUser(authorization).id().equals(userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Vous ne pouvez consulter que vos propres avis.");
        }
        return evaluationRepository.findByPatientId(userId).stream()
                .map(EvaluationResponse::fromEntity)
                .collect(Collectors.toList());
    }

    /**
     * Modifier une evaluation
     */
    public EvaluationResponse updateEvaluation(String authorization, String id, EvaluationUpdateRequest request) {
        Evaluation evaluation = findOwnEvaluation(authorization, id);

        if (request.rating() != null) {
            evaluation.setRating(request.rating());
        }
        if (request.comment() != null) {
            evaluation.setComment(request.comment());
        }
        evaluation.setUpdatedAt(new Date());

        Evaluation updated = evaluationRepository.save(evaluation);
        logger.info("Evaluation modifiee avec succes : ID={}", id);
        evaluationEventPublisher.publishUpdated(toEvent(updated));
        return EvaluationResponse.fromEntity(updated);
    }

    /**
     * Supprimer une evaluation
     */
    public void deleteEvaluation(String authorization, String id) {
        Evaluation evaluation = findOwnEvaluation(authorization, id);
        evaluationRepository.deleteById(id);
        logger.info("Evaluation supprimee avec succes : ID={}", id);
        evaluationEventPublisher.publishDeleted(toEvent(evaluation));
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
        response.put("totalReviews", total);
        response.put("totalEvaluations", total);
        return response;
    }
}
