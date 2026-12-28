package com.tunicare.evaluation_service.client;

import com.tunicare.evaluation_service.client.feign.ProviderFeign;
import feign.FeignException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/**
 * Verifie l'existence du professionnel de sante aupres de Provider-Service (OpenFeign).
 */
@Component
public class ProviderClient {

    private static final Logger logger = LoggerFactory.getLogger(ProviderClient.class);

    private final ProviderFeign providerFeign;

    public ProviderClient(ProviderFeign providerFeign) {
        this.providerFeign = providerFeign;
    }

    public record ProviderDto(String displayName, String email) {
    }

    /**
     * Ne fait rien si le prestataire existe. Memes erreurs que getProvider.
     */
    public void checkProviderExists(String providerId) {
        getProvider(providerId);
    }

    /**
     * Nom et email du prestataire. 404 s'il n'existe pas, 503 si Provider-Service est indisponible.
     */
    public ProviderDto getProvider(String providerId) {
        try {
            return providerFeign.getProvider(providerId);
        } catch (FeignException.NotFound e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,
                    "Professionnel de santé introuvable : " + providerId, e);
        } catch (FeignException e) {
            // Delai depasse, erreur 5xx ou aucune instance dans Eureka
            logger.error("Provider-Service indisponible : {}", e.getMessage());
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Provider-Service indisponible : existence du professionnel non vérifiable.", e);
        }
    }
}
