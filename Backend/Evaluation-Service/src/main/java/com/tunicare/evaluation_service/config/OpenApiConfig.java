package com.tunicare.evaluation_service.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI customOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("TuniCare - Evaluation Service API")
                        .version("1.0.0")
                        .description("Microservice de gestion des évaluations et avis des médecins pour la plateforme TuniCare.")
                        .contact(new Contact()
                                .name("TuniCare Team - Evaluation Service")
                                .email("contact@tunicare.com"))
                        .license(new License().name("Apache 2.0").url("http://springdoc.org")));
    }
}
