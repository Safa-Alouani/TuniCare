package com.tunicare.evaluation_service.repository;

import com.google.cloud.firestore.Firestore;
import com.google.cloud.firestore.QueryDocumentSnapshot;
import com.tunicare.evaluation_service.messaging.event.AppointmentCompletedEvent;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Rendez-vous termines recus par RabbitMQ. Ils sont conserves dans Firestore
 * pour ne pas etre perdus au redemarrage du service.
 */
@Repository
public class EligibleAppointmentRepository {

    private static final String COLLECTION_NAME = "eligible_appointments";

    private final Firestore firestore;
    // Utilise uniquement sans Firestore (tests)
    private final Map<String, AppointmentCompletedEvent> inMemoryStore = new ConcurrentHashMap<>();

    public EligibleAppointmentRepository(@Autowired(required = false) Firestore firestore) {
        this.firestore = firestore;
    }

    public void save(AppointmentCompletedEvent event) {
        if (firestore == null) {
            inMemoryStore.put(event.getAppointmentId(), event);
            return;
        }
        // L'identifiant du rendez-vous sert de cle : un message recu deux fois ne cree pas de doublon
        EvaluationRepository.await(firestore.collection(COLLECTION_NAME).document(event.getAppointmentId()).set(event));
    }

    public Optional<AppointmentCompletedEvent> findById(String appointmentId) {
        if (firestore == null) {
            return Optional.ofNullable(inMemoryStore.get(appointmentId));
        }
        return EvaluationRepository.await(firestore.collection(COLLECTION_NAME)
                        .whereEqualTo("appointmentId", appointmentId).limit(1).get())
                .getDocuments().stream().findFirst()
                .map(EligibleAppointmentRepository::toEvent);
    }

    public List<AppointmentCompletedEvent> findByPatientId(String patientId) {
        if (firestore == null) {
            return inMemoryStore.values().stream().filter(a -> patientId.equals(a.getPatientId())).toList();
        }
        return EvaluationRepository.await(firestore.collection(COLLECTION_NAME)
                        .whereEqualTo("patientId", patientId).get())
                .getDocuments().stream()
                .map(EligibleAppointmentRepository::toEvent)
                .toList();
    }

    private static AppointmentCompletedEvent toEvent(QueryDocumentSnapshot document) {
        return document.toObject(AppointmentCompletedEvent.class);
    }
}
