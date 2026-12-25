package com.tunicare.evaluation_service.client;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.server.ResponseStatusException;

/**
 * Client REST vers Provider-Service : verifie l'existence du professionnel de sante.
 */
@Component
public class ProviderClient {

    private static final Logger logger = LoggerFactory.getLogger(ProviderClient.class);

    private final RestTemplate restTemplate;
    private final String providerServiceUrl;

    public ProviderClient(RestTemplate restTemplate,
                          @Value("${services.provider.url}") String providerServiceUrl) {
        this.restTemplate = restTemplate;
        this.providerServiceUrl = providerServiceUrl;
    }

    public record ProviderDto(String displayName, String email) {
    }

    /**
     * Ne fait rien si le prestataire existe. 404 s'il n'existe pas, 503 si Provider-Service est indisponible.
     */
    public void checkProviderExists(String providerId) {
        get("/api/providers/{id}/summary", String.class, providerId);
    }

    /**
     * Nom et email du prestataire. Memes erreurs que checkProviderExists.
     */
    public ProviderDto getProvider(String providerId) {
        return get("/api/providers/{id}", ProviderDto.class, providerId);
    }

    private <T> T get(String path, Class<T> type, String providerId) {
        try {
            return restTemplate.getForObject(providerServiceUrl + path, type, providerId);
        } catch (HttpClientErrorException.NotFound e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,
                    "Professionnel de santé introuvable : " + providerId, e);
        } catch (RestClientException | IllegalStateException e) {
            // IllegalStateException : aucune instance de provider-service dans Eureka
            logger.error("Provider-Service indisponible : {}", e.getMessage());
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Provider-Service indisponible : existence du professionnel non vérifiable.", e);
        }
    }
}
