package net.chaimae.ebankbot.credit;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Map;

/**
 * HTTP client used by the Telegram bot to talk to credit-service internal endpoints.
 * Every /api/internal/** call is authenticated with the shared X-Bot-Api-Key header.
 */
@Component
public class HttpBankApiClient implements BankApiClient {

    public static final String BOT_API_KEY_HEADER = "X-Bot-Api-Key";

    private final RestClient creditClient;
    private final String botApiKey;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public HttpBankApiClient(
            @Value("${ebank.credit-service.url:http://localhost:8059}") String creditServiceUrl,
            @Value("${ebank.bot.api-key:ebank-bot-secret}") String botApiKey) {
        this.creditClient = RestClient.builder().baseUrl(creditServiceUrl).build();
        this.botApiKey = botApiKey;
    }

    @Override
    public CustomerInfo associateTelegram(String code, Long telegramUserId) {
        try {
            CustomerInfo customer = creditClient.post()
                    .uri("/api/internal/telegram/associate")
                    .header(BOT_API_KEY_HEADER, botApiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("code", code, "telegramUserId", telegramUserId))
                    .retrieve()
                    .body(CustomerInfo.class);
            if (customer == null) {
                throw new BankApiException("Réponse vide du service crédit.");
            }
            return customer;
        } catch (RestClientResponseException e) {
            throw new BankApiException(extractErrorMessage(e));
        } catch (ResourceAccessException e) {
            throw new BankApiException("Le service crédit est indisponible.");
        }
    }

    @Override
    public void unlinkTelegram(Long telegramUserId) {
        try {
            creditClient.post()
                    .uri("/api/internal/telegram/unlink")
                    .header(BOT_API_KEY_HEADER, botApiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("telegramUserId", telegramUserId))
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientResponseException e) {
            throw new BankApiException(extractErrorMessage(e));
        } catch (ResourceAccessException e) {
            throw new BankApiException("Le service crédit est indisponible.");
        }
    }

    @Override
    public CustomerInfo getTelegramLink(Long telegramUserId) {
        try {
            CustomerInfo customer = creditClient.get()
                    .uri("/api/internal/telegram/link/{telegramUserId}", telegramUserId)
                    .header(BOT_API_KEY_HEADER, botApiKey)
                    .retrieve()
                    .body(CustomerInfo.class);
            if (customer == null) {
                throw new BankApiException("Aucun client E-Bank n'est associé à ce compte Telegram.");
            }
            return customer;
        } catch (RestClientResponseException e) {
            throw new BankApiException(extractErrorMessage(e));
        } catch (ResourceAccessException e) {
            throw new BankApiException("Le service crédit est indisponible.");
        }
    }

    @Override
    public CreditRequestInfo submitTelegramCredit(TelegramCreditPayload payload) {
        try {
            CreditRequestInfo created = creditClient.post()
                    .uri("/api/internal/credits/telegram")
                    .header(BOT_API_KEY_HEADER, botApiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .body(CreditRequestInfo.class);
            if (created == null) {
                throw new BankApiException("Réponse vide du service crédit.");
            }
            return created;
        } catch (RestClientResponseException e) {
            throw new BankApiException(extractErrorMessage(e));
        } catch (ResourceAccessException e) {
            throw new BankApiException("Le service crédit est indisponible.");
        }
    }

    @Override
    public List<CreditRequestInfo> getTelegramCredits(Long telegramUserId) {
        try {
            List<CreditRequestInfo> credits = creditClient.get()
                    .uri("/api/internal/credits/telegram/{telegramUserId}", telegramUserId)
                    .header(BOT_API_KEY_HEADER, botApiKey)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {
                    });
            return credits != null ? credits : List.of();
        } catch (RestClientResponseException e) {
            throw new BankApiException(extractErrorMessage(e));
        } catch (ResourceAccessException e) {
            throw new BankApiException("Le service crédit est indisponible.");
        }
    }

    private String extractErrorMessage(RestClientResponseException e) {
        String body = e.getResponseBodyAsString();
        if (body != null && !body.isBlank()) {
            try {
                Map<?, ?> error = objectMapper.readValue(body, Map.class);
                StringBuilder message = new StringBuilder();
                Object mainMessage = error.get("message");
                if (mainMessage != null) {
                    message.append(mainMessage);
                }
                Object fieldErrors = error.get("fieldErrors");
                if (fieldErrors instanceof Map<?, ?> errors && !errors.isEmpty()) {
                    if (!message.isEmpty()) {
                        message.append(" ");
                    }
                    message.append(errors.values().stream().map(String::valueOf).reduce((a, b) -> a + " " + b).orElse(""));
                }
                if (!message.isEmpty()) {
                    return message.toString();
                }
            } catch (Exception ignored) {
                // Fall back to the HTTP status below when the body is not JSON.
            }
        }
        return "Erreur du service crédit (statut " + e.getStatusCode().value() + ").";
    }
}
