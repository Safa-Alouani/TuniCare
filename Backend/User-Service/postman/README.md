# TuniCare Auth API - Postman

## Préparation

1. Définir dans `.env.local` un `JWT_SECRET` aléatoire d'au moins 32 caractères, `JWT_TTL=3600` et un `MAILER_DSN` SMTP de test.
2. Appliquer les migrations avec `php bin/console doctrine:migrations:migrate`.
3. Créer le premier administrateur avec `php bin/console app:create-admin`.
4. Démarrer l'API depuis la racine du projet :

   ```powershell
   php -S 127.0.0.1:8000 -t public
   ```

5. Importer `TuniCare-Auth.postman_collection.json`, puis renseigner `adminEmail` et `adminPassword`.

Les e-mails de réinitialisation contiennent le token à copier dans la variable `resetToken` avant d'exécuter la requête 16. L'API ne renvoie pas le token dans la réponse.

Les exemples sont à usage de développement : utilisez des identifiants uniques pour chaque exécution. La requête de création d'un agent et les opérations d'approbation/désactivation nécessitent un JWT administrateur.

## Endpoints

| Méthode | Endpoint | Accès |
| --- | --- | --- |
| POST | `/api/auth/register/insured` | Public |
| POST | `/api/auth/register/health-professional` | Public, compte en attente |
| POST | `/api/auth/login` | Public |
| POST | `/api/auth/logout` | Authentifié |
| POST | `/api/auth/password/forgot` | Public |
| POST | `/api/auth/password/reset` | Public, token à usage unique |
| GET, PATCH | `/api/users/me` | Authentifié |
| PUT | `/api/users/me/password` | Authentifié |
| GET | `/api/admin/users` | Administrateur |
| GET | `/api/admin/health-professionals/pending` | Administrateur |
| POST | `/api/admin/agents` | Administrateur |
| PATCH | `/api/admin/users/{id}/status` | Administrateur (`{"active": true/false}`) |
