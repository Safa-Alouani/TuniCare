package com.tunicare.evaluation_service.messaging;

import com.tunicare.evaluation_service.client.ProviderClient;
import com.tunicare.evaluation_service.messaging.event.EvaluationEvent;
import com.tunicare.evaluation_service.model.Evaluation;
import com.tunicare.evaluation_service.repository.EvaluationRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class EvaluationEmailListenerTests {

    private static final EvaluationEvent EVENT = new EvaluationEvent("e1", "a1", "p1", 4, 4.5, 2);

    // Sans Firestore, le repository travaille en memoire
    private final EvaluationRepository repository = new EvaluationRepository(null);
    private final ProviderClient providerClient = mock(ProviderClient.class);
    private final JavaMailSender mailSender = mock(JavaMailSender.class);
    private final EvaluationEmailListener listener =
            new EvaluationEmailListener(repository, providerClient, mailSender, "tunicare@example.com");

    private void saveEvaluation() {
        repository.save(new Evaluation("e1", "a1", "1", "p1", 4, "Très bien", null, null));
    }

    @Test
    void sendsReviewToTheProvider() {
        saveEvaluation();
        when(providerClient.getProvider("p1")).thenReturn(new ProviderClient.ProviderDto("Dr Test", "doc@example.com"));

        listener.sendEmail(EVENT);

        ArgumentCaptor<SimpleMailMessage> mail = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(mail.capture());
        assertThat(mail.getValue().getTo()).containsExactly("doc@example.com");
        assertThat(mail.getValue().getText()).contains("Dr Test", "4/5", "Très bien", "4,5/5 (2 avis)");
    }

    @Test
    void sendsNothingWhenProviderHasNoEmail() {
        saveEvaluation();
        when(providerClient.getProvider("p1")).thenReturn(new ProviderClient.ProviderDto("Dr Test", null));
        listener.sendEmail(EVENT);
        verifyNoInteractions(mailSender);
    }

    @Test
    void sendsNothingWhenReviewWasDeleted() {
        listener.sendEmail(EVENT);
        verifyNoInteractions(mailSender);
    }
}
