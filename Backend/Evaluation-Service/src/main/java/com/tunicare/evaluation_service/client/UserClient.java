package com.tunicare.evaluation_service.client;

import com.tunicare.evaluation_service.client.feign.UserFeign;
import feign.FeignException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

/**
 * Verifie l'identite de l'utilisateur aupres de User-Service (OpenFeign) a partir de son token JWT.
 */
@Component
public class UserClient {

    private static final Logger logger = LoggerFactory.getLogger(UserClient.class);
    private static final String PATIENT_ROLE = "ROLE_INSURED";

    private final UserFeign userFeign;

    public UserClient(UserFeign userFeign) {
        this.userFeign = userFeign;
    }

    public record UserDto(String id, List<String> roles) {
        public boolean isPatient() {
            return roles != null && roles.contains(PATIENT_ROLE);
        }
    }

    public record ProfileResponse(UserDto user) {
    }

    /**
     * Retourne l'utilisateur connecte. 401 si le token est absent ou refuse, 503 si User-Service est indisponible.
     */
    public UserDto getCurrentUser(String authorization) {
        if (authorization == null || authorization.isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Un token d'accès est obligatoire.");
        }

        try {
            ProfileResponse response = userFeign.getProfile(authorization);
            if (response != null && response.user() != null && response.user().id() != null) {
                return response.user();
            }
            logger.error("Reponse User-Service inattendue : utilisateur absent");
        } catch (FeignException.Unauthorized | FeignException.Forbidden e) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Token d'accès invalide ou expiré.", e);
        } catch (FeignException e) {
            // Delai depasse, erreur 5xx ou aucune instance dans Eureka
            logger.error("User-Service indisponible : {}", e.getMessage());
        }
        throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "User-Service indisponible : identité de l'utilisateur non vérifiable.");
    }
}
