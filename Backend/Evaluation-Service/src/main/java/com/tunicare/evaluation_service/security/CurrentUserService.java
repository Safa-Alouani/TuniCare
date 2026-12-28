package com.tunicare.evaluation_service.security;

import com.tunicare.evaluation_service.client.UserClient;
import com.tunicare.evaluation_service.client.UserClient.UserDto;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Service;

/**
 * Donne l'utilisateur connecte.
 * Profil "keycloak" : lu dans le jeton deja valide par Spring Security.
 * Sinon : demande a User-Service, qui emet et verifie ses propres jetons.
 */
@Service
public class CurrentUserService {

    private final UserClient userClient;

    public CurrentUserService(UserClient userClient) {
        this.userClient = userClient;
    }

    public UserDto getCurrentUser(String authorization) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication instanceof JwtAuthenticationToken jwt) {
            return new UserDto(jwt.getToken().getSubject(),
                    jwt.getAuthorities().stream().map(GrantedAuthority::getAuthority).toList());
        }
        return userClient.getCurrentUser(authorization);
    }
}
