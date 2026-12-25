package com.tunicare.evaluation_service.messaging;

import com.tunicare.evaluation_service.client.ProviderClient;
import com.tunicare.evaluation_service.messaging.event.EvaluationEvent;
import com.tunicare.evaluation_service.model.Evaluation;
import com.tunicare.evaluation_service.repository.EvaluationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

/**
 * Previent le professionnel de sante par email lorsqu'il recoit un nouvel avis.
 * L'envoi est asynchrone (RabbitMQ) : le patient n'attend pas, et une panne du serveur mail ne bloque pas son avis.
 */
@Component
public class EvaluationEmailListener {

    private static final Logger logger = LoggerFactory.getLogger(EvaluationEmailListener.class);

    private final EvaluationRepository evaluationRepository;
    private final ProviderClient providerClient;
    private final JavaMailSender mailSender;
    private final String sender;

    public EvaluationEmailListener(EvaluationRepository evaluationRepository,
                                   ProviderClient providerClient,
                                   JavaMailSender mailSender,
                                   @Value("${notification.mail.from}") String sender) {
        this.evaluationRepository = evaluationRepository;
        this.providerClient = providerClient;
        this.mailSender = mailSender;
        this.sender = sender;
    }

    @RabbitListener(queues = "${rabbitmq.queue.evaluation-email}")
    public void sendEmail(EvaluationEvent event) {
        Evaluation evaluation = evaluationRepository.findById(event.evaluationId()).orElse(null);
        if (evaluation == null) {
            logger.info("Email non envoye : l'evaluation {} a ete supprimee", event.evaluationId());
            return;
        }

        ProviderClient.ProviderDto provider = providerClient.getProvider(event.providerId());
        if (provider.email() == null || provider.email().isBlank()) {
            logger.warn("Email non envoye : le professionnel {} n'a pas d'adresse email", event.providerId());
            return;
        }

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(sender);
        message.setTo(provider.email());
        message.setSubject("TuniCare : vous avez reçu un nouvel avis");
        message.setText(body(provider, evaluation, event));
        mailSender.send(message);
        logger.info("Email envoye au professionnel {} pour l'evaluation {}", event.providerId(), event.evaluationId());
    }

    private static String body(ProviderClient.ProviderDto provider, Evaluation evaluation, EvaluationEvent event) {
        String comment = evaluation.getComment() == null || evaluation.getComment().isBlank()
                ? "Aucun commentaire"
                : evaluation.getComment();
        return """
                Bonjour %s,

                Un patient vient de vous donner un avis sur TuniCare.

                Note : %d/5
                Commentaire : %s

                Votre note moyenne est maintenant de %s/5 (%d avis).

                L'équipe TuniCare
                """.formatted(provider.displayName(), evaluation.getRating(), comment,
                String.valueOf(event.averageRating()).replace('.', ','), event.totalReviews());
    }
}
