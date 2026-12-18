package net.chaimae.ebankbot.credit;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class CreditBotFlowTest {

    private static final Long CHAT_ID = 42L;

    @TempDir
    Path tempDir;

    private FakeBankApi bankApi;
    private TelegramLinkService linkService;
    private CreditBotFlow flow;
    private RecordingMessenger messenger;

    @BeforeEach
    void setUp() {
        bankApi = new FakeBankApi();
        bankApi.validCodes.put("AB12CD34", new CustomerInfo(1L, "Chaimae", "Chaimae@gmail.com"));
        linkService = new TelegramLinkService(tempDir.resolve("links.properties").toString());
        flow = new CreditBotFlow(bankApi, linkService);
        messenger = new RecordingMessenger();
    }

    @Test
    void plainTextWithoutActiveFlowIsLeftToTheAiAssistant() {
        boolean handled = flow.handleMessage(CHAT_ID, "Bonjour, quel est mon solde ?", messenger);

        assertThat(handled).isFalse();
        assertThat(messenger.messages).isEmpty();
    }

    @Test
    void linkCommandWithAngularAssociationCodeLinksAccount() {
        flow.handleMessage(CHAT_ID, "/link AB12CD34", messenger);

        assertThat(linkService.getCustomerId(CHAT_ID)).contains(1L);
        assertThat(bankApi.associations).containsExactly("AB12CD34:42");
        assertThat(messenger.lastText()).contains("Compte lié avec succès").contains("Chaimae (#1)");
        assertThat(messenger.lastButtonsFlat()).contains("menu:credit", "menu:mycredits");
    }

    @Test
    void deepLinkStartWithCodeLinksAccount() {
        flow.handleMessage(CHAT_ID, "/start ab12cd34", messenger);

        assertThat(linkService.getCustomerId(CHAT_ID)).contains(1L);
        assertThat(messenger.lastText()).contains("Compte lié avec succès");
    }

    @Test
    void linkCommandWithoutCodePromptsAndAcceptsCodeOnNextMessage() {
        flow.handleMessage(CHAT_ID, "/link", messenger);
        assertThat(messenger.lastText()).contains("Associer Telegram").contains("/link CODE");

        flow.handleMessage(CHAT_ID, "BADCODE1", messenger);
        assertThat(messenger.lastText()).contains("Code d'association invalide ou expiré");
        assertThat(linkService.isLinked(CHAT_ID)).isFalse();

        flow.handleMessage(CHAT_ID, "ab12cd34", messenger);
        assertThat(linkService.getCustomerId(CHAT_ID)).contains(1L);
        assertThat(messenger.lastText()).contains("Compte lié avec succès");
    }

    @Test
    void creditWhenUnlinkedRequiresAssociationThenResumesAutomatically() {
        flow.handleMessage(CHAT_ID, "/credit", messenger);
        assertThat(messenger.lastText()).contains("associez d'abord votre compte Telegram").contains("/link CODE");
        assertThat(linkService.isLinked(CHAT_ID)).isFalse();

        flow.handleMessage(CHAT_ID, "AB12CD34", messenger);

        assertThat(linkService.getCustomerId(CHAT_ID)).contains(1L);
        assertThat(messenger.messages).anySatisfy(m -> assertThat(m.text()).contains("Compte lié avec succès"));
        // The credit flow resumed right after linking: amount is requested.
        assertThat(messenger.lastText()).contains("Bonjour Chaimae").contains("Quel montant souhaitez-vous emprunter");
        assertThat(bankApi.submittedPayloads).isEmpty();
    }

    @Test
    void backendAssociationIsUsedWhenLocalCacheIsEmpty() {
        // Bot restarted with empty local cache, but backend still has the association.
        bankApi.linkedCustomers.put(CHAT_ID, new CustomerInfo(1L, "Chaimae", "Chaimae@gmail.com"));

        flow.handleMessage(CHAT_ID, "/credit", messenger);

        assertThat(linkService.getCustomerId(CHAT_ID)).contains(1L);
        assertThat(messenger.lastText()).contains("Bonjour Chaimae").contains("Quel montant souhaitez-vous emprunter");
    }

    @Test
    void fullCreditFlowShowsRecapAndOnlySubmitsAfterExplicitConfirmation() {
        linkLocally(1L, "Chaimae");

        flow.handleMessage(CHAT_ID, "/credit", messenger);
        assertThat(messenger.lastText()).contains("Bonjour Chaimae").contains("Quel montant souhaitez-vous emprunter");

        flow.handleMessage(CHAT_ID, "50 000", messenger);
        assertThat(messenger.lastText()).contains("50 000,00 MAD").contains("Sur combien de mois");

        flow.handleMessage(CHAT_ID, "36 mois", messenger);
        String recap = messenger.lastText();
        assertThat(recap)
                .contains("Voici le récapitulatif")
                .contains("Chaimae (#1)")
                .contains("50 000,00 MAD")
                .contains("36 mois")
                .contains("Voulez-vous confirmer cette demande ?");
        assertThat(messenger.lastButtonsFlat()).contains("credit:confirm", "credit:cancel");
        // No request is sent to the credit microservice before confirmation.
        assertThat(bankApi.submittedPayloads).isEmpty();

        flow.handleCallback(CHAT_ID, "credit:confirm", messenger);

        assertThat(bankApi.submittedPayloads).hasSize(1);
        TelegramCreditPayload payload = bankApi.submittedPayloads.get(0);
        assertThat(payload.telegramUserId()).isEqualTo(CHAT_ID);
        assertThat(payload.amount()).isEqualByComparingTo("50000.00");
        assertThat(payload.durationMonths()).isEqualTo(36);
        assertThat(payload.creditType()).isNull();
        assertThat(payload.purpose()).isNull();

        String result = messenger.lastText();
        assertThat(result)
                .contains("Demande enregistrée")
                .contains("Votre référence : CR-2026-077")
                .contains("PENDING (En attente)")
                .contains("en attente de traitement");

        // Confirming again (double click) must not create a second request.
        flow.handleCallback(CHAT_ID, "credit:confirm", messenger);
        assertThat(bankApi.submittedPayloads).hasSize(1);
        assertThat(messenger.lastText()).contains("Aucune demande en attente");
    }

    @Test
    void typedConfirmationWorksButNonExplicitTextDoesNotSubmit() {
        linkLocally(1L, "Chaimae");
        flow.handleMessage(CHAT_ID, "/credit", messenger);
        flow.handleMessage(CHAT_ID, "15000", messenger);
        flow.handleMessage(CHAT_ID, "12", messenger);

        flow.handleMessage(CHAT_ID, "peut-être", messenger);
        assertThat(messenger.lastText()).contains("confirmer explicitement");
        assertThat(bankApi.submittedPayloads).isEmpty();

        flow.handleMessage(CHAT_ID, "oui, je confirme", messenger);
        assertThat(bankApi.submittedPayloads).hasSize(1);
        assertThat(messenger.lastText()).contains("CR-2026-077").contains("PENDING");
    }

    @Test
    void cancelAtRecapDoesNotCreateRequest() {
        linkLocally(1L, "Chaimae");
        flow.handleMessage(CHAT_ID, "/credit", messenger);
        flow.handleMessage(CHAT_ID, "20000", messenger);
        flow.handleMessage(CHAT_ID, "18", messenger);

        flow.handleCallback(CHAT_ID, "credit:cancel", messenger);

        assertThat(bankApi.submittedPayloads).isEmpty();
        assertThat(messenger.lastText()).contains("Opération annulée").contains("Aucune demande n'a été enregistrée");

        flow.handleCallback(CHAT_ID, "credit:confirm", messenger);
        assertThat(bankApi.submittedPayloads).isEmpty();
        assertThat(messenger.lastText()).contains("Aucune demande en attente");
    }

    @Test
    void validationErrorsKeepTheConversationOnTheSameQuestion() {
        linkLocally(1L, "Chaimae");
        flow.handleMessage(CHAT_ID, "/credit", messenger);

        flow.handleMessage(CHAT_ID, "abc", messenger);
        assertThat(messenger.lastText()).contains("Montant invalide");

        flow.handleMessage(CHAT_ID, "50", messenger);
        assertThat(messenger.lastText()).contains("compris entre 100 et 10 000 000");

        flow.handleMessage(CHAT_ID, "50000,555", messenger);
        assertThat(messenger.lastText()).contains("Montant invalide");

        flow.handleMessage(CHAT_ID, "50000,5", messenger);
        assertThat(messenger.lastText()).contains("50 000,50 MAD").contains("Sur combien de mois");

        flow.handleMessage(CHAT_ID, "3", messenger);
        assertThat(messenger.lastText()).contains("comprise entre 6 et 360 mois");

        flow.handleMessage(CHAT_ID, "abc", messenger);
        assertThat(messenger.lastText()).contains("Durée invalide");

        flow.handleMessage(CHAT_ID, "12", messenger);
        assertThat(messenger.lastText()).contains("récapitulatif");
        assertThat(bankApi.submittedPayloads).isEmpty();
    }

    @Test
    void myCreditsRequiresAssociationAndListsRequestsWithReference() {
        flow.handleMessage(CHAT_ID, "/mycredits", messenger);
        assertThat(messenger.lastText()).contains("/link CODE");

        linkLocally(1L, "Chaimae");
        flow.handleMessage(CHAT_ID, "/mycredits", messenger);
        assertThat(messenger.lastText()).contains("aucune demande de crédit");

        bankApi.credits = List.of(
                new CreditRequestInfo(12L, "CR-2026-012", 1L, "Chaimae", "PERSONAL",
                        new BigDecimal("45000.00"), 24, "Achat ordinateur", "APPROVED", "WEB",
                        "2026-12-10T09:30:00", null, "Nadia", "Dossier conforme", "2026-12-11T10:00:00"),
                new CreditRequestInfo(15L, "CR-2026-015", 1L, "Chaimae", "PERSONAL",
                        new BigDecimal("50000.00"), 36, "Demande de crédit", "PENDING", "TELEGRAM",
                        "2026-12-17T14:05:00", null, null, null, null)
        );

        flow.handleMessage(CHAT_ID, "/mycredits", messenger);

        String list = messenger.lastText();
        assertThat(list)
                .contains("Vos demandes de crédit (2)")
                .contains("CR-2026-012")
                .contains("APPROVED (Acceptée)")
                .contains("Dossier conforme")
                .contains("CR-2026-015")
                .contains("PENDING (En attente)")
                .contains("10/12/2026 à 09:30");
    }

    @Test
    void unlinkCallsBackendAndRemovesLocalLink() {
        linkLocally(1L, "Chaimae");

        flow.handleMessage(CHAT_ID, "/unlink", messenger);

        assertThat(linkService.isLinked(CHAT_ID)).isFalse();
        assertThat(bankApi.linkedCustomers).doesNotContainKey(CHAT_ID);
        assertThat(messenger.lastText()).contains("dissocié");
    }

    @Test
    void serviceErrorOnConfirmationIsReportedToTheUser() {
        linkLocally(1L, "Chaimae");
        flow.handleMessage(CHAT_ID, "/credit", messenger);
        flow.handleMessage(CHAT_ID, "20000", messenger);
        flow.handleMessage(CHAT_ID, "12", messenger);
        bankApi.submitError = new BankApiException("Le service crédit est indisponible.");

        flow.handleCallback(CHAT_ID, "credit:confirm", messenger);

        assertThat(messenger.lastText()).contains("n'a pas pu être enregistrée").contains("indisponible");
    }

    private void linkLocally(long customerId, String name) {
        linkService.link(CHAT_ID, customerId);
        bankApi.linkedCustomers.put(CHAT_ID, new CustomerInfo(customerId, name, "chaimae@gmail.com"));
    }

    // ------------------------------------------------------------------ fakes

    private static final class RecordingMessenger implements BotMessenger {
        private final List<SentMessage> messages = new ArrayList<>();

        @Override
        public void send(Long chatId, String text) {
            messages.add(new SentMessage(chatId, text, List.of()));
        }

        @Override
        public void sendWithButtons(Long chatId, String text, List<List<BotButton>> buttons) {
            messages.add(new SentMessage(chatId, text, buttons));
        }

        String lastText() {
            return messages.get(messages.size() - 1).text();
        }

        List<List<BotButton>> lastButtons() {
            return messages.get(messages.size() - 1).buttons();
        }

        List<String> lastButtonsFlat() {
            return lastButtons().stream().flatMap(List::stream).map(BotButton::callbackData).toList();
        }
    }

    private record SentMessage(Long chatId, String text, List<List<BotButton>> buttons) {
    }

    private static final class FakeBankApi implements BankApiClient {
        private final Map<String, CustomerInfo> validCodes = new HashMap<>();
        private final Set<String> usedCodes = new HashSet<>();
        private final Map<Long, CustomerInfo> linkedCustomers = new HashMap<>();
        private final List<String> associations = new ArrayList<>();
        private final List<TelegramCreditPayload> submittedPayloads = new ArrayList<>();
        private List<CreditRequestInfo> credits = new ArrayList<>();
        private BankApiException submitError;
        private long nextId = 77L;

        @Override
        public CustomerInfo associateTelegram(String code, Long telegramUserId) {
            associations.add(code + ":" + telegramUserId);
            CustomerInfo customer = validCodes.get(code);
            if (customer == null || usedCodes.contains(code)) {
                throw new BankApiException("Code d'association invalide ou expiré. Générez un nouveau code dans Angular.");
            }
            usedCodes.add(code);
            linkedCustomers.put(telegramUserId, customer);
            return customer;
        }

        @Override
        public void unlinkTelegram(Long telegramUserId) {
            linkedCustomers.remove(telegramUserId);
        }

        @Override
        public CustomerInfo getTelegramLink(Long telegramUserId) {
            CustomerInfo customer = linkedCustomers.get(telegramUserId);
            if (customer == null) {
                throw new BankApiException("Aucun client E-Bank n'est associé à ce compte Telegram.");
            }
            return customer;
        }

        @Override
        public CreditRequestInfo submitTelegramCredit(TelegramCreditPayload payload) {
            if (submitError != null) {
                throw submitError;
            }
            CustomerInfo customer = linkedCustomers.get(payload.telegramUserId());
            if (customer == null) {
                throw new BankApiException("Ce compte Telegram n'est pas associé à un client E-Bank.");
            }
            submittedPayloads.add(payload);
            long id = nextId++;
            return new CreditRequestInfo(id, "CR-2026-" + String.format("%03d", id), customer.id(), customer.name(),
                    payload.creditType() != null ? payload.creditType() : "PERSONAL",
                    payload.amount().setScale(2), payload.durationMonths(), "Demande de crédit",
                    "PENDING", "TELEGRAM", "2026-12-17T14:05:00", "2026-12-17T14:05:00", null, null, null);
        }

        @Override
        public List<CreditRequestInfo> getTelegramCredits(Long telegramUserId) {
            CustomerInfo customer = linkedCustomers.get(telegramUserId);
            if (customer == null) {
                throw new BankApiException("Aucun client E-Bank n'est associé à ce compte Telegram.");
            }
            return credits.stream().filter(c -> customer.id().equals(c.customerId())).toList();
        }
    }
}
