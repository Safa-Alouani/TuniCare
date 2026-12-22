package com.healthcare.provider.client;

import com.healthcare.provider.dto.InsurerDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(name = "coverage-service")
public interface CoverageClient {
    @GetMapping("/api/insurers/{insurerId}")
    InsurerDto getInsurer(@PathVariable("insurerId") String insurerId);
}
