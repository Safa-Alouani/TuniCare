package com.healthcare_api_gateway.healthcare_api_gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
@EnableDiscoveryClient
public class HealthcareApiGatewayApplication {

	public static void main(String[] args) {
		SpringApplication.run(
				HealthcareApiGatewayApplication.class, args
		);
	}

	@Bean
	public RouteLocator gatewayRoutes(RouteLocatorBuilder builder) {
		return builder.routes()

				.route("user-service", r -> r
						.path("/user-service/**")
						.uri("lb://USER-SERVICE"))

				.route("evaluation-service", r -> r
						.path("/api/evaluations/**")
						.uri("lb://EVALUATION-SERVICE"))

				// Documentation Swagger : http://localhost:9000/evaluation-service/swagger-ui.html
				.route("evaluation-service-docs", r -> r
						.path("/evaluation-service/**")
						.filters(f -> f.preserveHostHeader())
						.uri("lb://EVALUATION-SERVICE"))

				.route("provider-service", r -> r
						.path("/api/providers/**")
						.uri("lb://PROVIDER-SERVICE"))

				.build();
	}
}
