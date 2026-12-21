package net.chaimae.notificationservice.security;

import java.util.Set;

public record AuthenticatedUser(
        Long customerId,
        String subject,
        String username,
        String email,
        Set<String> roles
) {
}
