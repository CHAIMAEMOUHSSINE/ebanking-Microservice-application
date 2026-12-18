package net.chaimae.creditservice.security;

import java.util.Set;

/**
 * Identity resolved from the Keycloak JWT for the current request.
 */
public record AuthenticatedUser(
        Long customerId,
        String subject,
        String username,
        String email,
        Set<String> roles
) {
    public boolean isAdvisor() {
        return roles.contains("ROLE_CONSEILLER");
    }

    public boolean isClient() {
        return roles.contains("ROLE_CLIENT");
    }
}
