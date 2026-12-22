package com.healthcare.provider.client;

import com.healthcare.provider.dto.RatingSummary;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(name = "evaluation-service")
public interface EvaluationClient {
    @GetMapping("/api/evaluations/provider/{providerId}/summary")
    RatingSummary getSummary(@PathVariable("providerId") String providerId);
}