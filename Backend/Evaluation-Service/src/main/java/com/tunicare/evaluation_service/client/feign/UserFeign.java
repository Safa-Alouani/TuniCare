package com.tunicare.evaluation_service.client.feign;

import com.tunicare.evaluation_service.client.UserClient.ProfileResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;

/** Appels REST vers User-Service (Symfony), dont les routes commencent par /user-service. */
@FeignClient(name = "user-service", path = "/user-service")
public interface UserFeign {

    @GetMapping("/api/users/me")
    ProfileResponse getProfile(@RequestHeader(HttpHeaders.AUTHORIZATION) String authorization);
}
