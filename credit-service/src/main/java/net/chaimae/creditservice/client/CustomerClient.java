package net.chaimae.creditservice.client;

import net.chaimae.creditservice.dto.CustomerDto;
import net.chaimae.creditservice.exceptions.CustomerNotFoundException;
import net.chaimae.creditservice.exceptions.CustomerServiceUnavailableException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

@Component
public class CustomerClient {

    private final RestClient restClient;

    public CustomerClient(@Value("${customer.service.url:http://localhost:8056}") String baseUrl) {
        this.restClient = RestClient.builder().baseUrl(baseUrl).build();
    }

    public CustomerDto getCustomer(Long id) {
        try {
            CustomerDto customer = restClient.get()
                    .uri("/customers/{id}", id)
                    .retrieve()
                    .body(CustomerDto.class);
            if (customer == null) {
                throw new CustomerNotFoundException(id);
            }
            return customer;
        } catch (RestClientResponseException e) {
            if (e.getStatusCode().value() == 404) {
                throw new CustomerNotFoundException(id);
            }
            throw new CustomerServiceUnavailableException(
                    "Customer-Service a répondu avec le statut " + e.getStatusCode().value(), e);
        } catch (ResourceAccessException e) {
            throw new CustomerServiceUnavailableException("Customer-Service est indisponible", e);
        }
    }

    public CustomerDto findByEmail(String email) {
        if (email == null || email.isBlank()) {
            throw new CustomerNotFoundException("Aucun client E-Bank associé à ce compte (email absent du token).");
        }
        try {
            CustomerDto customer = restClient.get()
                    .uri(uriBuilder -> uriBuilder.path("/customers/by-email")
                            .queryParam("email", email.trim())
                            .build())
                    .retrieve()
                    .body(CustomerDto.class);
            if (customer == null) {
                throw new CustomerNotFoundException("Aucun client E-Bank trouvé pour l'email " + email);
            }
            return customer;
        } catch (RestClientResponseException e) {
            if (e.getStatusCode().value() == 404) {
                throw new CustomerNotFoundException("Aucun client E-Bank trouvé pour l'email " + email);
            }
            throw new CustomerServiceUnavailableException(
                    "Customer-Service a répondu avec le statut " + e.getStatusCode().value(), e);
        } catch (ResourceAccessException e) {
            throw new CustomerServiceUnavailableException("Customer-Service est indisponible", e);
        }
    }
}
