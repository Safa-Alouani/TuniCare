package com.healthcare_api_gateway.healthcare_api_gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

@SpringBootApplication
@EnableDiscoveryClient

public class HealthcareApiGatewayApplication {

	public static void main(String[] args) {
		SpringApplication.run(HealthcareApiGatewayApplication.class, args);
	}

}
