package com.tunicare.evaluation_service.config;

import com.google.auth.oauth2.GoogleCredentials;
import com.google.cloud.firestore.Firestore;
import com.google.cloud.firestore.FirestoreOptions;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Connexion a Firestore : emulateur local (Docker) ou projet Firebase dans le cloud.
 * Sans base accessible, le service refuse de demarrer au lieu de perdre des avis.
 */
@Configuration
@ConditionalOnProperty(name = "firebase.enabled", havingValue = "true", matchIfMissing = true)
public class FirebaseConfig {

    private static final Logger logger = LoggerFactory.getLogger(FirebaseConfig.class);

    @Bean(destroyMethod = "close")
    public Firestore firestore(@Value("${firebase.project-id}") String projectId,
                               @Value("${firebase.credentials.path:}") String credentialsPath,
                               @Value("${firebase.emulator-host:}") String emulatorHost) {
        FirestoreOptions.Builder options = FirestoreOptions.newBuilder().setProjectId(projectId);
        if (!emulatorHost.isBlank()) {
            logger.info("Firestore : emulateur {}", emulatorHost);
            return options.setEmulatorHost(emulatorHost).setCredentials(new FirestoreOptions.EmulatorCredentials())
                    .build().getService();
        }
        try {
            logger.info("Firestore : projet cloud {}", projectId);
            return options.setCredentials(credentials(credentialsPath)).build().getService();
        } catch (IOException e) {
            throw new IllegalStateException("Cle Firebase introuvable ou illisible. Renseigner FIREBASE_CREDENTIALS_PATH, "
                    + "ou FIRESTORE_EMULATOR_HOST pour utiliser l'emulateur (docker compose).", e);
        }
    }

    private static GoogleCredentials credentials(String path) throws IOException {
        if (!path.isBlank()) {
            try (InputStream key = Files.newInputStream(Path.of(path))) {
                return GoogleCredentials.fromStream(key);
            }
        }
        for (String name : new String[]{"firebase-service-account.json", "serviceAccountKey.json"}) {
            try (InputStream key = FirebaseConfig.class.getClassLoader().getResourceAsStream(name)) {
                if (key != null) {
                    return GoogleCredentials.fromStream(key);
                }
            }
        }
        return GoogleCredentials.getApplicationDefault();
    }
}
