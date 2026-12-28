package com.tunicare.evaluation_service;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

// Sans base, Eureka ni RabbitMQ : le test ne depend pas de ce qui tourne sur la machine
@SpringBootTest(properties = {"firebase.enabled=false", "eureka.client.enabled=false",
		"spring.rabbitmq.listener.simple.auto-startup=false"})
class EvaluationServiceApplicationTests {

	@Test
	void contextLoads() {
	}

}
