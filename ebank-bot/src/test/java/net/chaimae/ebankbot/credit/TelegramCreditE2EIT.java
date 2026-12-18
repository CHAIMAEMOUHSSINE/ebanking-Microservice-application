package net.chaimae.ebankbot.credit;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.http.MediaType;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Optional full end-to-end check with real Keycloak, credit-service and Kafka:
 * - obtains a Keycloak token for client1 (password grant, realm ebank)
 * - generates a Telegram association code from the authenticated Angular API
 * - drives the Telegram credit conversation with that code
 * - verifies that nothing is created before confirmation, then the reference is created once
 *   and is visible in the advisor list, and /mycredits shows it.
 *
 * Run with EBANK_E2E=true once Keycloak (8080), credit-service (8059) and Kafka (9092) are running.
 */
@EnabledIfEnvironmentVariable(named = "EBANK_E2E", matches = "true")
class TelegramCreditE2EIT {

    private static final String KEYCLOAK = System.getProperty("ebank.keycloak.url", "http://localhost:8080");
    private static final String CREDIT_URL = System.getProperty("ebank.credit.url", "http://localhost:8059");
    private static final String BOT_API_KEY = System.getProperty("ebank.bot.api-key", "ebank-bot-secret");

    @TempDir
    Path tempDir;

    @Test
    void telegramAssociationFromAngularThenConfirmedCreditRequest() {
        RestClient http = RestClient.create();
        String clientToken = passwordToken(http, "client1", "client123");
        String advisorToken = passwordToken(http, "conseiller1", "conseiller123");

        int creditsBefore = advisorCredits(http, advisorToken).size();

        // 1. Angular (authenticated) generates the one-time association code
        Map<?, ?> association = http.post()
                .uri(CREDIT_URL + "/api/telegram/association-code")
                .header("Authorization", "Bearer " + clientToken)
                .retrieve()
                .body(Map.class);
        String code = String.valueOf(association.get("code"));
        assertThat(code).hasSize(8);

        // 2. Telegram bot conversation using the real internal API
        HttpBankApiClient bankApi = new HttpBankApiClient(CREDIT_URL, BOT_API_KEY);
        TelegramLinkService linkService = new TelegramLinkService(tempDir.resolve("links.properties").toString());
        CreditBotFlow flow = new CreditBotFlow(bankApi, linkService);
        RecordingMessenger messenger = new RecordingMessenger();
        // Unique Telegram user id for each run so a previous run cannot leave an existing association.
        long chatId = 900_000_000L + (System.nanoTime() % 1_000_000_000L);

        flow.handleMessage(chatId, "/credit", messenger);
        assertThat(messenger.lastText()).contains("associez d'abord votre compte Telegram");

        flow.handleMessage(chatId, "/link " + code, messenger);
        assertThat(linkService.getCustomerId(chatId)).contains(1L);
        assertThat(messenger.allTexts()).anySatisfy(text -> assertThat(text).contains("Compte lié avec succès"));
        // The pending /credit flow resumes automatically right after linking.
        assertThat(messenger.lastText()).contains("Bonjour Chaimae").contains("Quel montant souhaitez-vous emprunter");

        flow.handleMessage(chatId, "50000", messenger);
        flow.handleMessage(chatId, "36", messenger);
        assertThat(messenger.lastText())
                .contains("récapitulatif")
                .contains("50 000,00 MAD")
                .contains("36 mois")
                .contains("Voulez-vous confirmer cette demande ?");

        // Before confirmation: no request stored
        assertThat(advisorCredits(http, advisorToken)).hasSize(creditsBefore);

        // Cancellation does not store anything either
        flow.handleCallback(chatId, "credit:cancel", messenger);
        assertThat(advisorCredits(http, advisorToken)).hasSize(creditsBefore);

        // New conversation + explicit confirmation -> stored once with reference CR-YYYY-NNN
        flow.handleMessage(chatId, "/credit", messenger);
        flow.handleMessage(chatId, "50000", messenger);
        flow.handleMessage(chatId, "36", messenger);
        flow.handleCallback(chatId, "credit:confirm", messenger);

        String confirmation = messenger.lastText();
        assertThat(confirmation).contains("Demande enregistrée").contains("PENDING (En attente)");
        Matcher matcher = Pattern.compile("CR-\\d{4}-\\d{3}").matcher(confirmation);
        assertThat(matcher.find()).isTrue();
        String reference = matcher.group();

        List<Map<String, Object>> advisorList = advisorCredits(http, advisorToken);
        assertThat(advisorList).hasSize(creditsBefore + 1);
        Map<String, Object> created = advisorList.stream()
                .filter(row -> reference.equals(row.get("reference")))
                .findFirst()
                .orElseThrow();
        assertThat(created.get("customerId")).isEqualTo(1);
        assertThat(created.get("source")).isEqualTo("TELEGRAM");
        assertThat(created.get("status")).isEqualTo("PENDING");
        assertThat(created.get("creditType")).isEqualTo("PERSONAL");

        // Client sees it in Angular + Telegram
        List<Map<String, Object>> myCredits = http.get()
                .uri(CREDIT_URL + "/api/credits/me")
                .header("Authorization", "Bearer " + clientToken)
                .retrieve()
                .body(new org.springframework.core.ParameterizedTypeReference<>() {
                });
        assertThat(myCredits).anySatisfy(row -> assertThat(row.get("reference")).isEqualTo(reference));

        flow.handleMessage(chatId, "/mycredits", messenger);
        assertThat(messenger.lastText()).contains(reference).contains("PENDING (En attente)");
    }

    private String passwordToken(RestClient http, String username, String password) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "password");
        form.add("client_id", "ebank-frontend");
        form.add("username", username);
        form.add("password", password);
        Map<?, ?> response = http.post()
                .uri(KEYCLOAK + "/realms/ebank/protocol/openid-connect/token")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form)
                .retrieve()
                .body(Map.class);
        return String.valueOf(response.get("access_token"));
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> advisorCredits(RestClient http, String advisorToken) {
        return http.get()
                .uri(CREDIT_URL + "/api/credits")
                .header("Authorization", "Bearer " + advisorToken)
                .retrieve()
                .body(List.class);
    }

    private static final class RecordingMessenger implements BotMessenger {
        private final List<Sent> messages = new ArrayList<>();

        @Override
        public void send(Long chatId, String text) {
            messages.add(new Sent(text, List.of()));
        }

        @Override
        public void sendWithButtons(Long chatId, String text, List<List<BotButton>> buttons) {
            messages.add(new Sent(text, buttons));
        }

        String lastText() {
            return messages.get(messages.size() - 1).text();
        }

        List<String> allTexts() {
            return messages.stream().map(Sent::text).toList();
        }
    }

    private record Sent(String text, List<List<BotButton>> buttons) {
    }
}
