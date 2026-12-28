# Evaluation-Service

Avis et notes des patients sur les professionnels de santé.

## Lancer

Depuis la racine du projet, avec Docker Desktop démarré :

```powershell
docker compose up -d --build --wait
powershell -ExecutionPolicy Bypass -File docker/demo.ps1
```

Le script de démonstration appelle l'API par la Gateway et vérifie chaque code HTTP (200, 201, 204, 400, 401, 403, 404, 409).

| Page | Adresse | Compte |
|---|---|---|
| Swagger par la Gateway | http://localhost:9000/evaluation-service/swagger-ui.html | jeton à coller dans *Authorize* |
| Eureka | http://localhost:8761 | |
| Keycloak | http://localhost:8180 | `admin` / `admin` |
| RabbitMQ | http://localhost:15672 | `tunicare` / `tunicare` |
| Emails envoyés | http://localhost:8025 | |
| Prometheus | http://localhost:9090 | |
| Grafana | http://localhost:3000/d/evaluation-service | lecture sans compte |

Utilisateurs de test (mot de passe = nom) : `patient1`, `patient2` (rôle `INSURED`), `medecin1` (rôle `HEALTH_PROFESSIONAL`).
Ces comptes et mots de passe sont réservés à la démonstration locale.

Copier un jeton dans le presse-papiers, pour Swagger :

```powershell
(Invoke-RestMethod -Method Post http://localhost:8180/realms/tunicare/protocol/openid-connect/token -Body @{grant_type='password'; client_id='tunicare-frontend'; username='patient1'; password='patient1'}).access_token | Set-Clipboard
```

Arrêter : `docker compose down`. Les avis sont conservés dans un volume ; `docker compose down -v` les efface.

## Lancer sans Docker

`mvnw spring-boot:run`, avec l'une de ces variables :

- `FIREBASE_CREDENTIALS_PATH` : chemin de la clé du projet Firebase ;
- `FIRESTORE_EMULATOR_HOST` : adresse d'un émulateur Firestore.

Sans base accessible, le service refuse de démarrer.

Sans le profil `keycloak`, le service accepte les jetons de User-Service et les vérifie en l'appelant. Avec `SPRING_PROFILES_ACTIVE=keycloak`, il accepte uniquement ceux de Keycloak.

## Comment ça marche

Création d'un avis (`POST /api/evaluations`) :

1. La **Gateway** reçoit la requête et trouve `EVALUATION-SERVICE` dans **Eureka** (`lb://`).
2. **Spring Security** vérifie le jeton de **Keycloak** : 401 s'il est absent ou invalide, 403 si le rôle n'est pas `INSURED`.
3. Le service demande le rendez-vous à Appointment-Service avec **OpenFeign**. S'il est indisponible, il utilise l'événement `appointment.completed` reçu par **RabbitMQ** et enregistré dans Firestore.
4. Il vérifie que le rendez-vous appartient au patient, puis que le médecin existe (OpenFeign vers Provider-Service).
5. Il refuse un deuxième avis pour le même médecin : 409.
6. Il enregistre l'avis dans **Firestore** et publie `evaluation.created` dans RabbitMQ.
7. Un écouteur reçoit cet événement et envoie un email au médecin, sans faire attendre le patient.

| Couche | Dossier | Rôle |
|---|---|---|
| Contrôleur | `controller` | Routes HTTP et documentation Swagger |
| Service | `service` | Règles métier |
| Repository | `repository` | Accès à Firestore |
| Clients | `client`, `client/feign` | Appels OpenFeign et traduction des erreurs |
| Messages | `messaging` | RabbitMQ |
| Sécurité | `security` | Règles d'accès et utilisateur connecté |

## Questions possibles

**Pourquoi OpenFeign ?** On déclare une interface Java, et Feign fait l'appel HTTP. `@FeignClient(name = "provider-service")` donne le nom Eureka : aucune adresse ni port en dur, et la charge est répartie entre les instances.

**Que se passe-t-il si Provider-Service est arrêté ?** Feign abandonne après 2 s de connexion ou 3 s de lecture et lance une `FeignException`. `ProviderClient` la transforme en 503. Aucun avis n'est enregistré.

**Différence entre 401 et 403 ?** 401 : on ne sait pas qui vous êtes. 403 : on sait qui vous êtes, mais vous n'avez pas le droit.

**Comment le jeton est-il vérifié ?** Keycloak le signe avec sa clé privée. Le service télécharge les clés publiques (JWKS) et contrôle la signature, l'expiration et l'émetteur. Il n'appelle pas Keycloak à chaque requête.

**D'où viennent les rôles ?** Du champ `realm_access.roles` du jeton. `SecurityConfig` ajoute le préfixe `ROLE_` attendu par `hasRole`.

**Pourquoi l'émetteur et les clés ont-ils deux adresses différentes ?** Le jeton contient l'adresse vue par le navigateur (`localhost:8180`). Dans Docker, le service joint Keycloak par le nom du conteneur (`keycloak:8080`).

**Pourquoi désactiver CSRF ?** Une attaque CSRF utilise le cookie envoyé automatiquement par le navigateur. Ici il n'y a pas de cookie : le jeton est ajouté dans un en-tête.

**Pourquoi RabbitMQ en plus de REST ?** REST quand on a besoin de la réponse tout de suite (le médecin existe-t-il ?). RabbitMQ quand on peut continuer sans attendre (email).

**Et si RabbitMQ est arrêté quand on publie ?** L'avis reste enregistré et l'erreur est journalisée, mais l'événement est perdu. Amélioration possible : le pattern *Outbox*.

**Pourquoi un Dockerfile en deux étapes ?** Maven et le code source restent dans la première. L'image finale contient seulement Java et le `.jar`, et ne s'exécute pas en `root`.

**Comment l'ordre de démarrage est-il garanti ?** `depends_on` avec `condition: service_healthy` : le service attend qu'Eureka, RabbitMQ, Keycloak et sa base répondent vraiment.

**À quoi servent Prometheus et Grafana ?** Prometheus lit `/actuator/prometheus` toutes les 10 s et garde l'historique. Grafana l'affiche.

**Que fait la CI ?** À chaque push ou pull request qui touche ce service, GitHub Actions lance les tests puis construit l'image Docker.

## S'entraîner à une modification

- Commentaire obligatoire : `@NotBlank` sur `comment` dans `EvaluationRequest`.
- Autre longueur maximale : `@Size` dans `EvaluationRequest` et `EvaluationUpdateRequest`.
- Autoriser un administrateur à supprimer un avis : `SecurityConfig` (rôle), puis `findOwnEvaluation` dans `EvaluationService`.
- Nouvelle route, par exemple les avis d'au moins 4 étoiles : contrôleur, puis service.

Après chaque changement : `mvnw test`, puis `docker compose up -d --build --wait evaluation-service`.
