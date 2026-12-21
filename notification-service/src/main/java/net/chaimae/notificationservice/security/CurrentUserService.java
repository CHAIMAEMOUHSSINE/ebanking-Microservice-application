package net.chaimae.notificationservice.security;

import net.chaimae.notificationservice.client.CustomerClient;
import net.chaimae.notificationservice.dto.CustomerDto;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class CurrentUserService {

    private final CustomerClient customerClient;

    public CurrentUserService(CustomerClient customerClient) {
        this.customerClient = customerClient;
    }

    public AuthenticatedUser resolve(Jwt jwt) {
        if (jwt == null) {
            throw new AccessDeniedException("Authentification requise.");
        }
        Set<String> roles = SecurityConfig.extractAuthorities(jwt).stream()
                .map(GrantedAuthority::getAuthority)
                .collect(Collectors.toCollection(LinkedHashSet::new));

        String email = jwt.getClaimAsString("email");
        String username = firstNonBlank(jwt.getClaimAsString("preferred_username"), jwt.getSubject());
        Long customerId = resolveCustomerId(jwt, roles, email);

        return new AuthenticatedUser(customerId, jwt.getSubject(), username, email, roles);
    }

    private Long resolveCustomerId(Jwt jwt, Set<String> roles, String email) {
        Long claimCustomerId = parseLongClaim(jwt.getClaim("customer_id"));
        if (claimCustomerId != null) {
            return claimCustomerId;
        }
        if (roles.contains("ROLE_CLIENT")) {
            CustomerDto customer = customerClient.findByEmail(email);
            return customer.id();
        }
        return null;
    }

    private Long parseLongClaim(Object claim) {
        if (claim == null) {
            return null;
        }
        if (claim instanceof Number number) {
            return number.longValue();
        }
        String value = String.valueOf(claim).trim();
        if (value.isEmpty()) {
            return null;
        }
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private String firstNonBlank(String first, String fallback) {
        return (first != null && !first.isBlank()) ? first : fallback;
    }
}
