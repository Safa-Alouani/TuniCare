package com.tunicare.evaluation_service.repository;

import com.google.api.core.ApiFuture;
import com.google.cloud.firestore.DocumentReference;
import com.google.cloud.firestore.DocumentSnapshot;
import com.google.cloud.firestore.Firestore;
import com.google.cloud.firestore.QueryDocumentSnapshot;
import com.google.cloud.firestore.QuerySnapshot;
import com.google.cloud.firestore.WriteResult;
import com.tunicare.evaluation_service.model.Evaluation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Repository;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

@Repository
public class EvaluationRepository {

    private static final Logger logger = LoggerFactory.getLogger(EvaluationRepository.class);
    private static final String COLLECTION_NAME = "evaluations";
    private static final long FIRESTORE_TIMEOUT_SECONDS = 10;

    private final Firestore firestore;

    // In-memory fallback si Firestore n'est pas configure (aucun fichier de credentials)
    private final Map<String, Evaluation> inMemoryStore = new ConcurrentHashMap<>();

    @Autowired
    public EvaluationRepository(@Autowired(required = false) Firestore firestore) {
        this.firestore = firestore;
        if (this.firestore == null) {
            logger.warn("Client Firestore non disponible. Mode memoire active : les evaluations seront perdues a l'arret.");
        }
    }

    public Evaluation save(Evaluation evaluation) {
        if (evaluation.getId() == null || evaluation.getId().trim().isEmpty()) {
            evaluation.setId(UUID.randomUUID().toString());
        }

        if (firestore != null) {
            DocumentReference docRef = firestore.collection(COLLECTION_NAME).document(evaluation.getId());
            ApiFuture<WriteResult> future = docRef.set(evaluation);
            await(future);
            logger.info("Evaluation enregistree dans Firestore avec ID : {}", evaluation.getId());
            return evaluation;
        }

        inMemoryStore.put(evaluation.getId(), evaluation);
        return evaluation;
    }

    public Optional<Evaluation> findById(String id) {
        if (id == null) {
            return Optional.empty();
        }

        if (firestore != null) {
            DocumentReference docRef = firestore.collection(COLLECTION_NAME).document(id);
            ApiFuture<DocumentSnapshot> future = docRef.get();
            DocumentSnapshot document = await(future);
            if (document.exists()) {
                Evaluation evaluation = document.toObject(Evaluation.class);
                if (evaluation != null) {
                    evaluation.setId(document.getId());
                    return Optional.of(evaluation);
                }
            }
            return Optional.empty();
        }

        return Optional.ofNullable(inMemoryStore.get(id));
    }

    public List<Evaluation> findByProviderId(String providerId) {
        List<Evaluation> results = new ArrayList<>();

        if (firestore != null) {
            ApiFuture<QuerySnapshot> future = firestore.collection(COLLECTION_NAME)
                    .whereEqualTo("providerId", providerId)
                    .get();
            List<QueryDocumentSnapshot> documents = await(future).getDocuments();
            for (QueryDocumentSnapshot document : documents) {
                Evaluation evaluation = document.toObject(Evaluation.class);
                if (evaluation != null) {
                    evaluation.setId(document.getId());
                    results.add(evaluation);
                }
            }
            return results;
        }

        for (Evaluation evaluation : inMemoryStore.values()) {
            if (providerId != null && providerId.equals(evaluation.getProviderId())) {
                results.add(evaluation);
            }
        }
        return results;
    }

    public List<Evaluation> findAll() {
        List<Evaluation> results = new ArrayList<>();

        if (firestore != null) {
            ApiFuture<QuerySnapshot> future = firestore.collection(COLLECTION_NAME).get();
            List<QueryDocumentSnapshot> documents = await(future).getDocuments();
            for (QueryDocumentSnapshot document : documents) {
                Evaluation evaluation = document.toObject(Evaluation.class);
                if (evaluation != null) {
                    evaluation.setId(document.getId());
                    results.add(evaluation);
                }
            }
            return results;
        }

        results.addAll(inMemoryStore.values());
        return results;
    }

    public List<Evaluation> findByPatientId(String patientId) {
        if (firestore != null) {
            List<Evaluation> results = new ArrayList<>();
            ApiFuture<QuerySnapshot> future = firestore.collection(COLLECTION_NAME)
                    .whereEqualTo("patientId", patientId)
                    .get();
            for (QueryDocumentSnapshot document : await(future).getDocuments()) {
                Evaluation evaluation = document.toObject(Evaluation.class);
                evaluation.setId(document.getId());
                results.add(evaluation);
            }
            return results;
        }

        return inMemoryStore.values().stream()
                .filter(e -> patientId.equals(e.getPatientId()))
                .toList();
    }

    public Optional<Evaluation> findByAppointmentId(String appointmentId) {
        if (appointmentId == null) {
            return Optional.empty();
        }

        if (firestore != null) {
            ApiFuture<QuerySnapshot> future = firestore.collection(COLLECTION_NAME)
                    .whereEqualTo("appointmentId", appointmentId)
                    .limit(1)
                    .get();
            List<QueryDocumentSnapshot> documents = await(future).getDocuments();
            if (!documents.isEmpty()) {
                QueryDocumentSnapshot doc = documents.get(0);
                Evaluation evaluation = doc.toObject(Evaluation.class);
                if (evaluation != null) {
                    evaluation.setId(doc.getId());
                    return Optional.of(evaluation);
                }
            }
            return Optional.empty();
        }

        return inMemoryStore.values().stream()
                .filter(e -> appointmentId.equals(e.getAppointmentId()))
                .findFirst();
    }

    public void deleteById(String id) {
        if (id == null) {
            return;
        }

        if (firestore != null) {
            DocumentReference docRef = firestore.collection(COLLECTION_NAME).document(id);
            await(docRef.delete());
            logger.info("Evaluation supprimee de Firestore avec ID : {}", id);
        }

        inMemoryStore.remove(id);
    }

    public boolean existsById(String id) {
        if (id == null) {
            return false;
        }

        if (firestore != null) {
            DocumentSnapshot doc = await(firestore.collection(COLLECTION_NAME).document(id).get());
            return doc.exists();
        }

        return inMemoryStore.containsKey(id);
    }

    /**
     * Attend la reponse de Firestore. Une panne donne une erreur 503 : ne jamais confirmer
     * un enregistrement qui n'a pas eu lieu.
     */
    static <T> T await(ApiFuture<T> future) {
        try {
            return future.get(FIRESTORE_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw unavailable(e);
        } catch (ExecutionException | TimeoutException e) {
            throw unavailable(e);
        }
    }

    private static ResponseStatusException unavailable(Exception e) {
        logger.error("Firestore indisponible : {}", e.toString());
        return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Base de données Firestore indisponible.", e);
    }
}
