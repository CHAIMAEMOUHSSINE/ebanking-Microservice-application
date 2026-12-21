package net.chaimae.notificationservice.client;

import net.chaimae.notificationservice.dto.CustomerDto;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.util.List;

@Component
public class CustomerClient {

    private final RestClient restClient;

    public CustomerClient(@Value("${customer.service.url:http://localhost:8056}") String baseUrl) {
        this.restClient = RestClient.builder().baseUrl(baseUrl).build();
    }

    public CustomerDto findByEmail(String email) {
        if (email == null || email.isBlank()) {
            throw new AccessDeniedException("Aucun client E-Bank associé à ce compte (email absent du token).");
        }
        try {
            CustomerDto customer = restClient.get()
                    .uri(uriBuilder -> uriBuilder.path("/customers/by-email")
                            .queryParam("email", email.trim())
                            .build())
                    .retrieve()
                    .body(CustomerDto.class);
            if (customer == null) {
                throw new AccessDeniedException("Aucun client E-Bank trouvé pour l'email " + email);
            }
            return customer;
        } catch (RestClientResponseException e) {
            if (e.getStatusCode().value() == 404) {
                // Fallback for Customer-Service instances without /customers/by-email
                try {
                    List<?> customers = restClient.get().uri("/customers").retrieve().body(List.class);
                    if (customers != null) {
                        for (Object item : customers) {
                            if (item instanceof java.util.Map<?, ?> map
                                    && map.get("email") != null
                                    && email.trim().equalsIgnoreCase(String.valueOf(map.get("email")))) {
                                Object id = map.get("id");
                                return new CustomerDto(
                                        id instanceof Number number ? number.longValue() : Long.parseLong(String.valueOf(id)),
                                        map.get("name") != null ? String.valueOf(map.get("name")) : null,
                                        String.valueOf(map.get("email")));
                            }
                        }
                    }
                } catch (RuntimeException ignored) {
                    // fall through to access denied
                }
                throw new AccessDeniedException("Aucun client E-Bank trouvé pour l'email " + email);
            }
            throw new AccessDeniedException("Impossible de résoudre le client E-Bank (Customer-Service indisponible).");
        } catch (ResourceAccessException e) {
            throw new AccessDeniedException("Impossible de résoudre le client E-Bank (Customer-Service indisponible).");
        }
    }
}
