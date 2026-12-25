package com.tunicare.evaluation_service.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

    public static final String EXCHANGE = "mediconnect.events";
    public static final String APPOINTMENT_COMPLETED_QUEUE = "evaluation.appointment.completed";
    public static final String APPOINTMENT_COMPLETED_ROUTING_KEY = "appointment.completed";

    @Value("${rabbitmq.exchange.name:" + EXCHANGE + "}")
    private String exchangeName;

    @Value("${rabbitmq.queue.appointment-completed:" + APPOINTMENT_COMPLETED_QUEUE + "}")
    private String appointmentCompletedQueueName;

    @Value("${rabbitmq.routing-key.appointment-completed:" + APPOINTMENT_COMPLETED_ROUTING_KEY + "}")
    private String appointmentCompletedRoutingKey;

    @Bean
    public TopicExchange eventExchange() {
        return new TopicExchange(exchangeName);
    }

    @Bean
    public Queue appointmentCompletedQueue() {
        return QueueBuilder.durable(appointmentCompletedQueueName).build();
    }

    @Bean
    public Binding appointmentCompletedBinding(Queue appointmentCompletedQueue, TopicExchange eventExchange) {
        return BindingBuilder.bind(appointmentCompletedQueue)
                .to(eventExchange)
                .with(appointmentCompletedRoutingKey);
    }

    @Bean
    public Queue evaluationEmailQueue(@Value("${rabbitmq.queue.evaluation-email}") String queueName) {
        return QueueBuilder.durable(queueName).build();
    }

    @Bean
    public Binding evaluationEmailBinding(Queue evaluationEmailQueue, TopicExchange eventExchange,
                                          @Value("${rabbitmq.routing-key.evaluation-created}") String routingKey) {
        return BindingBuilder.bind(evaluationEmailQueue).to(eventExchange).with(routingKey);
    }

    @Bean
    public MessageConverter jsonMessageConverter() {
        return new JacksonJsonMessageConverter();
    }
}
