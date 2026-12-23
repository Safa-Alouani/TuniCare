package com.tunicare.evaluation_service.client;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

/**
 * Client REST vers User-Service : verifie l'identite de l'utilisateur a partir de son token JWT.
 */
@Component
public class UserClient {

    private static final Logger logger = LoggerFactory.getLogger(UserClient.class);
    private static final String PATIENT_ROLE = "ROLE_INSURED";

    private final RestTemplate restTemplate;
    private final String userServiceUrl;

    public UserClient(RestTemplate restTemplate,
                      @Value("${services.user.url}") String userServiceUrl) {
        this.restTemplate = restTemplate;
        this.userServiceUrl = userServiceUrl;
    }

    public record UserDto(String id, List<String> roles) {
        public boolean isPatient() {
            return roles != null && roles.contains(PATIENT_ROLE);
        }
    }

    record ProfileResponse(UserDto user) {
    }

    /**
     * Retourne l'utilisateur connecte. 401 si le token est absent ou refuse, 503 si User-Service est indisponible.
     */
    public UserDto getCurrentUser(String authorization) {
        if (authorization == null || authorization.isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Un token d'accès est obligatoire.");
        }

        HttpHeaders headers = new HttpHeaders();
        headers.set(HttpHeaders.AUTHORIZATION, authorization);
        try {
            ProfileResponse response = restTemplate.exchange(userServiceUrl + "/api/users/me",
                    HttpMethod.GET, new HttpEntity<>(headers), ProfileResponse.class).getBody();
            if (response != null && response.user() != null && response.user().id() != null) {
                return response.user();
            }
            logger.error("Reponse User-Service inattendue : utilisateur absent");
        } catch (HttpClientErrorException.Unauthorized | HttpClientErrorException.Forbidden e) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Token d'accès invalide ou expiré.", e);
        } catch (RestClientException | IllegalStateException e) {
            // IllegalStateException : aucune instance de user-service dans Eureka
            logger.error("User-Service indisponible : {}", e.getMessage());
        }
        throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "User-Service indisponible : identité de l'utilisateur non vérifiable.");
    }
}
