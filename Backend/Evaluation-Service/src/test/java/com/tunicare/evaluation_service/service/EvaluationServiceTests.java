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
import com.tunicare.evaluation_service.repository.EligibleAppointmentRepository;
import com.tunicare.evaluation_service.repository.EvaluationRepository;
import com.tunicare.evaluation_service.security.CurrentUserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class EvaluationServiceTests {

    private static final String PATIENT = "Bearer patient";
    private static final String OTHER_PATIENT = "Bearer autre";

    private final UserClient userClient = mock(UserClient.class);
    private final ProviderClient providerClient = mock(ProviderClient.class);
    private final AppointmentClient appointmentClient = mock(AppointmentClient.class);
    private final EvaluationEventPublisher publisher = mock(EvaluationEventPublisher.class);
    private EvaluationService service;

    @BeforeEach
    void setUp() {
        // Sans Firestore, le repository travaille en memoire
        service = new EvaluationService(new EvaluationRepository(null),
                new EligibleAppointmentRepository(null), new CurrentUserService(userClient), providerClient,
                appointmentClient, publisher);
        when(userClient.getCurrentUser(PATIENT)).thenReturn(new UserClient.UserDto("1", List.of("ROLE_INSURED")));
        when(userClient.getCurrentUser(OTHER_PATIENT)).thenReturn(new UserClient.UserDto("2", List.of("ROLE_INSURED")));
        appointment("a1", "1", "p1", "COMPLETED");
    }

    private void appointment(String id, String patientId, String providerId, String status) {
        when(appointmentClient.getAppointmentById(id))
                .thenReturn(Optional.of(new AppointmentClient.AppointmentDto(id, patientId, providerId, status)));
    }

    private EvaluationResponse create(String appointmentId, int rating) {
        return service.createEvaluation(PATIENT, new EvaluationRequest(appointmentId, rating, "ok"));
    }

    private static void assertStatus(HttpStatus status, org.assertj.core.api.ThrowableAssert.ThrowingCallable call) {
        assertThatThrownBy(call).isInstanceOfSatisfying(ResponseStatusException.class,
                e -> assertThat(e.getStatusCode()).isEqualTo(status));
    }

    @Test
    void publishesEventWithProviderStatisticsOnCreateUpdateAndDelete() {
        String id = create("a1", 5).getId();
        verify(publisher).publishCreated(new EvaluationEvent(id, "a1", "p1", 5, 5.0, 1));

        service.updateEvaluation(PATIENT, id, new EvaluationUpdateRequest(3, null));
        verify(publisher).publishUpdated(new EvaluationEvent(id, "a1", "p1", 3, 3.0, 1));

        service.deleteEvaluation(PATIENT, id);
        verify(publisher).publishDeleted(new EvaluationEvent(id, "a1", "p1", 3, 0.0, 0));
    }

    @Test
    void refusesUserWhoIsNotAPatient() {
        when(userClient.getCurrentUser("Bearer medecin"))
                .thenReturn(new UserClient.UserDto("9", List.of("ROLE_HEALTH_PROFESSIONAL")));
        assertStatus(HttpStatus.FORBIDDEN,
                () -> service.createEvaluation("Bearer medecin", new EvaluationRequest("a1", 5, null)));
    }

    @Test
    void refusesAppointmentOfAnotherPatient() {
        assertStatus(HttpStatus.FORBIDDEN,
                () -> service.createEvaluation(OTHER_PATIENT, new EvaluationRequest("a1", 5, null)));
    }

    @Test
    void refusesAppointmentNotCompleted() {
        appointment("a2", "1", "p1", "PENDING");
        assertStatus(HttpStatus.BAD_REQUEST, () -> create("a2", 5));
    }

    @Test
    void savesNothingWhenProviderServiceIsUnavailable() {
        doThrow(new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE)).when(providerClient).checkProviderExists("p1");
        assertStatus(HttpStatus.SERVICE_UNAVAILABLE, () -> create("a1", 5));
        assertThat(service.getEvaluationsByProviderId("p1")).isEmpty();
        verifyNoInteractions(publisher);
    }

    @Test
    void refusesSecondReviewOfSameProvider() {
        create("a1", 5);
        appointment("a2", "1", "p1", "COMPLETED");
        assertStatus(HttpStatus.CONFLICT, () -> create("a1", 4));
        assertStatus(HttpStatus.CONFLICT, () -> create("a2", 4));
    }

    @Test
    void usesRabbitMqEligibilityWhenAppointmentServiceIsUnavailable() {
        when(appointmentClient.getAppointmentById(any())).thenThrow(new IllegalStateException("indisponible"));
        assertStatus(HttpStatus.SERVICE_UNAVAILABLE, () -> create("a3", 4));

        service.registerEligibility(new AppointmentCompletedEvent("a3", "1", "p3"));
        assertThat(create("a3", 4).getProviderId()).isEqualTo("p3");
    }

    @Test
    void listsOnlyOwnAppointmentsNotYetEvaluated() {
        service.registerEligibility(new AppointmentCompletedEvent("a1", "1", "p1"));
        service.registerEligibility(new AppointmentCompletedEvent("a4", "1", "p4"));
        service.registerEligibility(new AppointmentCompletedEvent("a5", "2", "p5"));
        create("a1", 5);
        assertThat(service.getPendingAppointments(PATIENT))
                .extracting(AppointmentCompletedEvent::getAppointmentId).containsExactly("a4");
    }

    @Test
    void onlyAuthorCanUpdateDeleteOrListOwnReviews() {
        String id = create("a1", 5).getId();
        assertStatus(HttpStatus.FORBIDDEN,
                () -> service.updateEvaluation(OTHER_PATIENT, id, new EvaluationUpdateRequest(1, null)));
        assertStatus(HttpStatus.FORBIDDEN, () -> service.deleteEvaluation(OTHER_PATIENT, id));
        assertStatus(HttpStatus.FORBIDDEN, () -> service.getEvaluationsByUserId(OTHER_PATIENT, "1"));
        assertThat(service.getEvaluationsByUserId(PATIENT, "1")).hasSize(1);
    }
}
