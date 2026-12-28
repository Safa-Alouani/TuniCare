package com.tunicare.evaluation_service.client;

import com.tunicare.evaluation_service.client.feign.AppointmentFeign;
import feign.FeignException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.Serializable;
import java.util.Optional;

/**
 * Client REST pour interagir avec Appointment-Service (Fatma).
 * Appelle l'endpoint : GET http://appointment-service/api/appointments/{id}
 */
@Component
public class AppointmentClient {

    private static final Logger logger = LoggerFactory.getLogger(AppointmentClient.class);

    private final AppointmentFeign appointmentFeign;

    public AppointmentClient(AppointmentFeign appointmentFeign) {
        this.appointmentFeign = appointmentFeign;
    }

    /**
     * DTO representant la reponse attendue de Appointment-Service
     */
    public static class AppointmentDto implements Serializable {
        private static final long serialVersionUID = 1L;

        private String id;
        private String patientId;
        private String providerId;
        private String status;

        public AppointmentDto() {
        }

        public AppointmentDto(String id, String patientId, String providerId, String status) {
            this.id = id;
            this.patientId = patientId;
            this.providerId = providerId;
            this.status = status;
        }

        public String getId() {
            return id;
        }

        public void setId(String id) {
            this.id = id;
        }

        public String getPatientId() {
            return patientId;
        }

        public void setPatientId(String patientId) {
            this.patientId = patientId;
        }

        public String getProviderId() {
            return providerId;
        }

        public void setProviderId(String providerId) {
            this.providerId = providerId;
        }

        public String getStatus() {
            return status;
        }

        public void setStatus(String status) {
            this.status = status;
        }

        @Override
        public String toString() {
            return "AppointmentDto{" +
                    "id='" + id + '\'' +
                    ", patientId='" + patientId + '\'' +
                    ", providerId='" + providerId + '\'' +
                    ", status='" + status + '\'' +
                    '}';
        }
    }

    /**
     * Recupere un rendez-vous par son ID aupres de Appointment-Service
     */
    public Optional<AppointmentDto> getAppointmentById(String appointmentId) {
        try {
            return Optional.ofNullable(appointmentFeign.getAppointment(appointmentId));
        } catch (FeignException.NotFound e) {
            logger.warn("Rendez-vous introuvable (404) pour l'id : {}", appointmentId);
            return Optional.empty();
        } catch (FeignException e) {
            // Delai depasse, erreur 5xx ou aucune instance dans Eureka
            logger.error("Appointment-Service indisponible : {}", e.getMessage());
            throw new IllegalStateException("Appointment-Service indisponible : " + e.getMessage(), e);
        }
    }
}
