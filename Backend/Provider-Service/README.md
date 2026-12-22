# Provider Service — Healthcare & Insurance Microservices

A starter backend microservice built with **Java 17, Spring Boot 3.4.3, Spring Data MongoDB and REST APIs**.

## 1. What this service owns

- Healthcare providers: individual professionals and healthcare organizations.
- Provider locations / branches.
- Medical specialties and healthcare-service catalogues.
- Services offered by each provider at a particular location.
- Provider documents and their verification status.
- Network agreements between a provider and an insurer, including negotiated tariffs.
- Affiliations between an individual professional and a clinic / hospital.

This service does **not** own patient accounts, insurance policies, coverage decisions, appointments, claims or payments. Those belong to other microservices.

## 2. MongoDB data model

| Collection | Content |
|---|---|
| `providers` | Main provider document, embedded profiles, locations, specialty IDs, offered services and document metadata |
| `specialties` | Medical specialties catalogue |
| `healthcare_services` | Medical services catalogue |
| `network_agreements` | Agreements and embedded tariffs |
| `provider_affiliations` | Links between professionals and healthcare facilities |

MongoDB modelling choices:

- `ProfessionalProfile`, `OrganizationProfile`, locations, offered services and document metadata are embedded in a provider document because they are owned by that provider and commonly read together.
- `Specialty` and `HealthcareService` are separate catalogue documents. Providers store their IDs rather than duplicating all catalogue data.
- `NetworkAgreement` is a separate collection because it has its own lifecycle and can grow independently.
- `insurerId` is an external ID owned by Insurance Service. It is a normal string field, not a SQL foreign key and not a MongoDB cross-service DBRef.
- Actual document files are not stored inside MongoDB. Store files in object storage (for example S3 or MinIO) and save the returned `storageKey` here.

## 3. Run MongoDB

### Option A — Docker (easy)

From this project folder:

```bash
docker compose up -d
```

This starts MongoDB on `mongodb://localhost:27017` and stores data in a Docker volume.

### Option B — Existing local MongoDB

Make sure MongoDB is running on port `27017`. The default database is `health_provider_db`.

To use a different MongoDB connection string, define the `MONGODB_URI` environment variable, for example:

```bash
MONGODB_URI=mongodb://localhost:27017/health_provider_db
```

For Windows PowerShell:

```powershell
$env:MONGODB_URI="mongodb://localhost:27017/health_provider_db"
```

## 4. Run Spring Boot

Requirements: JDK 17 and Maven 3.9+.

```bash
mvn clean spring-boot:run
```

Or open the folder in IntelliJ IDEA, reload the Maven project, and run `ProviderServiceApplication`.

Base URL: `http://localhost:8082`

Health endpoint: `http://localhost:8082/actuator/health`

## 5. Suggested test sequence (Postman)

Follow this sequence because some requests need IDs returned by earlier requests.

### A. Create a medical specialty

`POST http://localhost:8082/api/specialties`

```json
{
  "code": "CARDIO",
  "name": "Cardiologie",
  "description": "Prise en charge des maladies cardiovasculaires"
}
```

Copy the returned `id` as `SPECIALTY_ID`.

### B. Create a healthcare service

`POST http://localhost:8082/api/healthcare-services`

```json
{
  "code": "CARDIO_CONSULT",
  "name": "Consultation cardiologique",
  "description": "Consultation avec un cardiologue",
  "category": "CONSULTATION"
}
```

Copy the returned `id` as `HEALTHCARE_SERVICE_ID`.

### C. Create a doctor provider

`POST http://localhost:8082/api/providers`

```json
{
  "providerCode": "DOC-0001",
  "kind": "INDIVIDUAL",
  "category": "DOCTOR",
  "displayName": "Dr Ahmed Ben Ali",
  "email": "ahmed@example.com",
  "phone": "+21620111222",
  "professionalProfile": {
    "firstName": "Ahmed",
    "lastName": "Ben Ali",
    "licenseNumber": "MED-12345"
  },
  "organizationProfile": null
}
```

The new provider starts with status `PENDING`. Copy its returned `id` as `PROVIDER_ID`.

### D. Add a provider location

`POST http://localhost:8082/api/providers/PROVIDER_ID/locations`

Replace `PROVIDER_ID` with the real value.

```json
{
  "name": "Cabinet principal",
  "address": "Avenue Habib Bourguiba",
  "city": "Tunis",
  "country": "Tunisia",
  "latitude": 36.8000,
  "longitude": 10.1800,
  "main": true,
  "active": true
}
```

Copy the generated location `id` as `LOCATION_ID`.

### E. Link the specialty

`POST http://localhost:8082/api/providers/PROVIDER_ID/specialties/SPECIALTY_ID`

No request body is needed.

### F. Add a service offered at that location

`POST http://localhost:8082/api/providers/PROVIDER_ID/services`

```json
{
  "healthcareServiceId": "HEALTHCARE_SERVICE_ID",
  "locationId": "LOCATION_ID",
  "durationMinutes": 30,
  "active": true
}
```

### G. Add a document metadata record

`POST http://localhost:8082/api/providers/PROVIDER_ID/documents`

```json
{
  "documentType": "PROFESSIONAL_LICENSE",
  "storageKey": "providers/DOC-0001/license.pdf",
  "issueDate": "2025-01-01",
  "expiryDate": "2028-01-01"
}
```

This endpoint registers the file's storage key. It does not upload the binary file. A real upload flow should first send the file to object storage, then save the returned storage key here.

Copy the document `id` as `DOCUMENT_ID`.

### H. Verify the document (admin operation)

`PATCH http://localhost:8082/api/providers/PROVIDER_ID/documents/DOCUMENT_ID/verification`

```json
{
  "status": "VERIFIED",
  "rejectionReason": null
}
```

### I. Activate the provider (admin operation)

`PATCH http://localhost:8082/api/providers/PROVIDER_ID/status?status=ACTIVE`

Business rule in this starter: a provider can be activated only after at least one document is registered and all its documents are verified.

### J. Create an agreement with an insurance company

`POST http://localhost:8082/api/agreements`

```json
{
  "providerId": "PROVIDER_ID",
  "insurerId": "INSURER-001",
  "agreementNumber": "AGR-2026-0001",
  "validFrom": "2026-01-01",
  "validTo": "2026-12-31",
  "tariffs": [
    {
      "healthcareServiceId": "HEALTHCARE_SERVICE_ID",
      "agreedAmount": 80.00,
      "currency": "TND"
    }
  ]
}
```

The agreement starts as `DRAFT`. Activate it only after its provider is active and the current date is inside the agreement period:

`PATCH http://localhost:8082/api/agreements/AGREEMENT_ID/status?status=ACTIVE`

## 6. Main endpoints

| Method | Endpoint | Purpose |
|---|---|---|
| POST | `/api/providers` | Create a provider |
| GET | `/api/providers` | List providers; optional `category`, `status`, `name` filters |
| GET | `/api/providers/{id}` | Get one provider |
| PUT | `/api/providers/{id}` | Update display name, email or phone |
| PATCH | `/api/providers/{id}/status?status=ACTIVE` | Change provider status |
| POST | `/api/providers/{id}/locations` | Add a location |
| POST | `/api/providers/{id}/specialties/{specialtyId}` | Link a specialty |
| DELETE | `/api/providers/{id}/specialties/{specialtyId}` | Unlink a specialty |
| POST | `/api/providers/{id}/services` | Add a service to a location |
| POST | `/api/providers/{id}/documents` | Register document metadata |
| PATCH | `/api/providers/{id}/documents/{documentId}/verification` | Verify/reject a document |
| GET | `/api/providers/{id}/agreements` | List a provider's agreements |
| POST | `/api/specialties` | Create a specialty |
| GET | `/api/specialties` | List specialties |
| POST | `/api/healthcare-services` | Create a healthcare service |
| GET | `/api/healthcare-services` | List healthcare services |
| POST | `/api/agreements` | Create an insurance network agreement |
| GET | `/api/agreements/{id}` | Get an agreement |
| PATCH | `/api/agreements/{id}/status?status=ACTIVE` | Change agreement status |
| POST | `/api/affiliations` | Link a professional to a facility |
| GET | `/api/affiliations/professional/{providerId}` | List a professional's affiliations |
| GET | `/api/affiliations/facility/{providerId}` | List professionals linked to a facility |

## 7. Example: create an organization provider

`POST /api/providers`

```json
{
  "providerCode": "CLINIC-0001",
  "kind": "ORGANIZATION",
  "category": "CLINIC",
  "displayName": "Clinique El Amen",
  "email": "contact@example.com",
  "phone": "+21671111222",
  "professionalProfile": null,
  "organizationProfile": {
    "legalName": "Clinique El Amen SARL",
    "registrationNumber": "REG-123456",
    "taxNumber": "TAX-123456"
  }
}
```

## 8. Important before production

This is a functional backend starter, not a fully production-hardened medical system. Before production:

1. Add Spring Security and validate JWT tokens from Auth Service. Protect status changes and document verification with admin roles.
2. Add real file upload to private object storage, virus scanning, access control and signed download URLs. Do not expose sensitive medical documents publicly.
3. Integrate `insurerId` with Insurance Service (REST or events) and validate that the insurer exists and is enabled.
4. Add pagination, sorting, audit logs, rate limiting, monitoring and automated tests.
5. Add a deliberate status-transition policy and check all legal / privacy requirements that apply to the deployment country.
6. Do not store patient health records in this Provider Service. Keep patient/clinical data in the appropriate protected service.

## 9. Notes

- The service uses `String` MongoDB IDs. Do not assume they are SQL numeric IDs.
- Collections and unique indexes are created automatically when MongoDB is available because `auto-index-creation` is enabled.
- The service does not connect directly to another microservice's database.
