package com.tunicare.evaluation_service.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;

import java.util.Collection;
import java.util.List;
import java.util.Map;

@Configuration
public class SecurityConfig {

    /**
     * Keycloak : signature, expiration et emetteur du jeton sont verifies avant le controleur.
     * Sans jeton valide : 401. Jeton valide mais mauvais role : 403.
     */
    @Bean
    @Profile("keycloak")
    public SecurityFilterChain keycloakSecurity(HttpSecurity http) throws Exception {
        return stateless(http)
                .authorizeHttpRequests(requests -> requests
                        .requestMatchers("/actuator/**", "/evaluation-service/**", "/error")
                        .permitAll()
                        .requestMatchers("/api/evaluations/pending", "/api/evaluations/user/**").hasRole("INSURED")
                        // Consulter les avis et les notes des medecins est public
                        .requestMatchers(HttpMethod.GET, "/api/evaluations/**").permitAll()
                        .requestMatchers("/api/evaluations/**").hasRole("INSURED")
                        .anyRequest().denyAll())
                .oauth2ResourceServer(server -> server.jwt(jwt -> jwt.jwtAuthenticationConverter(keycloakRoles())))
                .build();
    }

    /**
     * Sans Keycloak : EvaluationService verifie le jeton en appelant User-Service.
     */
    @Bean
    @Profile("!keycloak")
    public SecurityFilterChain userServiceSecurity(HttpSecurity http) throws Exception {
        return stateless(http)
                .authorizeHttpRequests(requests -> requests.anyRequest().permitAll())
                .build();
    }

    private static HttpSecurity stateless(HttpSecurity http) throws Exception {
        // Pas de cookie ni de session (jeton dans chaque requete) : la protection CSRF est inutile
        return http.csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .headers(Customizer.withDefaults());
    }

    /** Keycloak place les roles dans realm_access.roles ; Spring attend des autorites ROLE_xxx. */
    static JwtAuthenticationConverter keycloakRoles() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(SecurityConfig::realmRoles);
        return converter;
    }

    private static Collection<GrantedAuthority> realmRoles(Jwt jwt) {
        Map<String, Object> realmAccess = jwt.getClaimAsMap("realm_access");
        if (realmAccess == null || !(realmAccess.get("roles") instanceof Collection<?> roles)) {
            return List.of();
        }
        return roles.stream()
                .<GrantedAuthority>map(role -> new SimpleGrantedAuthority("ROLE_" + role))
                .toList();
    }
}
