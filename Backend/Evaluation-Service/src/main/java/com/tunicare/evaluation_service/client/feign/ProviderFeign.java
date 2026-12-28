package com.tunicare.evaluation_service.client.feign;

import com.tunicare.evaluation_service.client.ProviderClient.ProviderDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/** Appels REST vers Provider-Service, trouve par son nom dans Eureka. */
@FeignClient(name = "provider-service")
public interface ProviderFeign {

    @GetMapping("/api/providers/{id}")
    ProviderDto getProvider(@PathVariable("id") String id);
}
