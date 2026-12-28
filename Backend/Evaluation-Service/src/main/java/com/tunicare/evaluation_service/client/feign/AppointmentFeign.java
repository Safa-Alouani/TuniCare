package com.tunicare.evaluation_service.client.feign;

import com.tunicare.evaluation_service.client.AppointmentClient.AppointmentDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/** Appels REST vers Appointment-Service, trouve par son nom dans Eureka. */
@FeignClient(name = "appointment-service")
public interface AppointmentFeign {

    @GetMapping("/api/appointments/{id}")
    AppointmentDto getAppointment(@PathVariable("id") String id);
}
