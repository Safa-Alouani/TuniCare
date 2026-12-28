package com.tunicare.evaluation_service.security;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {"firebase.enabled=false", "eureka.client.enabled=false",
        "spring.rabbitmq.listener.simple.auto-startup=false"})
@AutoConfigureMockMvc
@ActiveProfiles("keycloak")
class KeycloakSecurityTests {

    private static final String INVALID_REVIEW = "{\"appointmentId\":\"a1\",\"rating\":9}";

    @Autowired
    private MockMvc mvc;

    @Test
    void readingReviewsIsPublic() throws Exception {
        mvc.perform(get("/api/evaluations/provider/p1")).andExpect(status().isOk());
        mvc.perform(get("/evaluation-service/v3/api-docs")).andExpect(status().isOk());
    }

    @Test
    void refusesRequestWithoutToken() throws Exception {
        mvc.perform(get("/api/evaluations/pending")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/evaluations").contentType(MediaType.APPLICATION_JSON).content(INVALID_REVIEW))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void refusesWrongRole() throws Exception {
        mvc.perform(post("/api/evaluations").with(jwt().authorities(roles("HEALTH_PROFESSIONAL")))
                        .contentType(MediaType.APPLICATION_JSON).content(INVALID_REVIEW))
                .andExpect(status().isForbidden());
    }

    @Test
    void letsPatientThroughAndExplainsInvalidData() throws Exception {
        mvc.perform(post("/api/evaluations").with(jwt().authorities(roles("INSURED")))
                        .contentType(MediaType.APPLICATION_JSON).content(INVALID_REVIEW))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("rating : La note maximale est 5"));
    }

    @Test
    void readsUserFromToken() throws Exception {
        mvc.perform(get("/api/evaluations/user/patient-1")
                        .with(jwt().jwt(token -> token.subject("patient-1")).authorities(roles("INSURED"))))
                .andExpect(status().isOk());
        mvc.perform(get("/api/evaluations/user/patient-2")
                        .with(jwt().jwt(token -> token.subject("patient-1")).authorities(roles("INSURED"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void ignoresTokenWithoutRoles() {
        Jwt token = Jwt.withTokenValue("t").header("alg", "none").subject("x").build();
        assertThat(SecurityConfig.keycloakRoles().convert(token).getAuthorities())
                .noneMatch(authority -> authority.getAuthority().startsWith("ROLE_"));
    }

    /** Autorites calculees par le vrai convertisseur, a partir du format des jetons Keycloak. */
    private static List<GrantedAuthority> roles(String role) {
        Jwt token = Jwt.withTokenValue("t").header("alg", "none").subject("x")
                .claim("realm_access", Map.of("roles", List.of(role))).build();
        return List.copyOf(SecurityConfig.keycloakRoles().convert(token).getAuthorities());
    }
}
