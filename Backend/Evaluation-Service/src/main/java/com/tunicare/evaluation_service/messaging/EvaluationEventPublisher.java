package com.tunicare.evaluation_service.messaging;

import com.tunicare.evaluation_service.messaging.event.EvaluationEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Publie les evenements d'evaluation vers RabbitMQ (destines a Provider-Service pour MAJ des stats medecin).
 *
 * Note de fiabilite / Resilience :
 * En cas d'indisponibilite temporaire de RabbitMQ, l'exception est interceptee et journalisee
 * pour eviter de faire echouer l'operation deja enregistree dans Firestore.
 * Pour une production a haute tolerance aux pannes, un pattern Transactional Outbox
 * est recommande pour garantir une livraison a 100%.
 */
@Component
public class EvaluationEventPublisher {

    private static final Logger logger = LoggerFactory.getLogger(EvaluationEventPublisher.class);

    private final RabbitTemplate rabbitTemplate;

    @Value("${rabbitmq.exchange.name}")
    private String exchangeName;

    @Value("${rabbitmq.routing-key.evaluation-created}")
    private String createdRoutingKey;

    @Value("${rabbitmq.routing-key.evaluation-updated}")
    private String updatedRoutingKey;

    @Value("${rabbitmq.routing-key.evaluation-deleted}")
    private String deletedRoutingKey;

    public EvaluationEventPublisher(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    public void publishCreated(EvaluationEvent event) {
        publish(createdRoutingKey, event);
    }

    public void publishUpdated(EvaluationEvent event) {
        publish(updatedRoutingKey, event);
    }

    public void publishDeleted(EvaluationEvent event) {
        publish(deletedRoutingKey, event);
    }

    private void publish(String routingKey, EvaluationEvent event) {
        try {
            rabbitTemplate.convertAndSend(exchangeName, routingKey, event);
            logger.info("Evenement publie : exchange={}, routingKey={}, event={}", exchangeName, routingKey, event);
        } catch (AmqpException e) {
            logger.error("Echec de publication RabbitMQ ({}) pour evaluationId={} : {}. " +
                    "A prevoir: pattern Outbox pour rejeu ulterieur.", routingKey, event.evaluationId(), e.getMessage());
        }
    }
}
