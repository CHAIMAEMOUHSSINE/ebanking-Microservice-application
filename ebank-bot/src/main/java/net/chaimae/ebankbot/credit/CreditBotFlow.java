package net.chaimae.ebankbot.credit;

import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.Normalizer;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Handles Telegram commands, the secure account association flow and the guided credit request flow.
 *
 * Security notes:
 * - A Telegram user is never trusted to declare which client it is: the association is created from
 *   the authenticated Angular session (temporary single-use code) and stored in the backend.
 * - During the credit conversation, data is only kept in memory. The credit microservice is called
 *   ONLY after the user explicitly confirms the recap.
 */
@Service
public class CreditBotFlow {

    private static final BigDecimal MIN_AMOUNT = new BigDecimal("100");
    private static final BigDecimal MAX_AMOUNT = new BigDecimal("10000000");
    private static final int MIN_DURATION = 6;
    private static final int MAX_DURATION = 360;
    private static final DateTimeFormatter DISPLAY_DATE_TIME =
            DateTimeFormatter.ofPattern("dd/MM/yyyy 'à' HH:mm", Locale.FRANCE);
    private static final Set<String> CONFIRM_WORDS = Set.of(
            "oui", "yes", "confirmer", "confirme", "confirm", "ok", "daccord");
    private static final Set<String> CANCEL_WORDS = Set.of(
            "non", "no", "annuler", "annule", "cancel");

    private final BankApiClient bankApiClient;
    private final TelegramLinkService linkService;
    private final Map<Long, ChatState> states = new ConcurrentHashMap<>();

    public CreditBotFlow(BankApiClient bankApiClient, TelegramLinkService linkService) {
        this.bankApiClient = bankApiClient;
        this.linkService = linkService;
    }

    /**
     * @return true when the message was handled by the banking/credit flow, false to let the AI assistant answer.
     */
    public boolean handleMessage(Long chatId, String rawText, BotMessenger messenger) {
        if (rawText == null) {
            return false;
        }
        String text = rawText.trim();
        if (text.isEmpty()) {
            return false;
        }

        if (text.startsWith("/")) {
            String[] parts = text.split("\\s+", 2);
            String command = parts[0].toLowerCase(Locale.ROOT);
            String argument = parts.length > 1 ? parts[1].trim() : null;
            switch (command) {
                case "/start" -> {
                    if (argument != null && !argument.isBlank() && !argument.startsWith("/")) {
                        // Telegram deep link: https://t.me/Bot?start=CODE
                        associate(chatId, argument.replace("/", "").trim(), states.get(chatId), messenger);
                    } else {
                        sendWelcome(chatId, messenger);
                    }
                    return true;
                }
                case "/help" -> {
                    sendHelp(chatId, messenger);
                    return true;
                }
                case "/link" -> {
                    if (argument != null && !argument.isBlank()) {
                        associate(chatId, argument.trim(), states.get(chatId), messenger);
                    } else {
                        ChatState state = new ChatState(FlowStep.LINK_CODE);
                        state.resumeCreditAfterLink = false;
                        states.put(chatId, state);
                        sendLinkInstructions(chatId, messenger, "🔐 Association du compte Telegram\n\n");
                    }
                    return true;
                }
                case "/unlink" -> {
                    unlink(chatId, messenger);
                    return true;
                }
                case "/credit" -> {
                    startCredit(chatId, messenger);
                    return true;
                }
                case "/mycredits" -> {
                    showMyCredits(chatId, messenger);
                    return true;
                }
                case "/cancel" -> {
                    cancel(chatId, messenger);
                    return true;
                }
                default -> {
                    messenger.send(chatId, "❓ Commande inconnue. Tapez /help pour voir les commandes disponibles.");
                    return true;
                }
            }
        }

        ChatState state = states.get(chatId);
        if (state == null) {
            return false;
        }
        synchronized (state) {
            if (states.get(chatId) != state) {
                return true;
            }
            handleStateInput(chatId, text, state, messenger);
        }
        return true;
    }

    /**
     * @return true when the callback button was handled by this flow.
     */
    public boolean handleCallback(Long chatId, String data, BotMessenger messenger) {
        if (data == null) {
            return false;
        }
        switch (data) {
            case "menu:start" -> sendWelcome(chatId, messenger);
            case "menu:credit" -> startCredit(chatId, messenger);
            case "menu:mycredits" -> showMyCredits(chatId, messenger);
            case "menu:link" -> {
                ChatState state = new ChatState(FlowStep.LINK_CODE);
                state.resumeCreditAfterLink = false;
                states.put(chatId, state);
                sendLinkInstructions(chatId, messenger, "🔐 Association du compte Telegram\n\n");
            }
            case "menu:help" -> sendHelp(chatId, messenger);
            case "credit:confirm" -> handleConfirmCallback(chatId, messenger);
            case "credit:cancel" -> cancel(chatId, messenger);
            default -> {
                return false;
            }
        }
        return true;
    }

    // ------------------------------------------------------------------ menus

    private void sendWelcome(Long chatId, BotMessenger messenger) {
        String linkInfo = linkService.getCustomerId(chatId)
                .map(id -> "\n\n🔗 Compte lié : client #" + id)
                .orElse("\n\n⚠️ Aucun compte bancaire lié. Cliquez sur « Associer Telegram » dans Angular puis envoyez /link CODE.");
        messenger.sendWithButtons(chatId,
                "👋 Bienvenue sur eBank Assistant !\n\n"
                        + "Je peux vous aider pour vos comptes bancaires et vos demandes de crédit."
                        + linkInfo,
                mainMenuButtons());
    }

    private void sendHelp(Long chatId, BotMessenger messenger) {
        messenger.send(chatId, """
                🏦 Assistant eBank — Aide

                Commandes disponibles :
                /start — Menu principal
                /link CODE — Associer ce Telegram à votre compte E-Bank avec le code généré dans Angular
                /unlink — Dissocier ce compte Telegram
                /credit — Demander un crédit
                /mycredits — Consulter vos demandes de crédit
                /cancel — Annuler l'opération en cours
                /help — Afficher cette aide

                Pour associer votre compte : connectez-vous à E-Bank (Angular), cliquez sur
                « Associer Telegram », puis envoyez ici /link CODE (ou utilisez le lien proposé).""");
    }

    private List<List<BotButton>> mainMenuButtons() {
        return List.of(
                List.of(new BotButton("💳 Demander un crédit", "menu:credit"),
                        new BotButton("📄 Mes demandes", "menu:mycredits")),
                List.of(new BotButton("🔗 Associer Telegram", "menu:link"),
                        new BotButton("❓ Aide", "menu:help"))
        );
    }

    private List<List<BotButton>> confirmationButtons() {
        return List.of(List.of(
                new BotButton("✅ Confirmer", "credit:confirm"),
                new BotButton("❌ Annuler", "credit:cancel")));
    }

    // ------------------------------------------------------------------ association (Angular code)

    private void sendLinkInstructions(Long chatId, BotMessenger messenger, String intro) {
        messenger.send(chatId, intro
                + "1. Connectez-vous à E-Bank dans Angular (http://localhost:4200).\n"
                + "2. Dans l'espace client, cliquez sur « Associer Telegram ».\n"
                + "3. Envoyez ici le code affiché : /link CODE\n\n"
                + "Exemple : /link AB12CD34\n(/cancel pour annuler)");
    }

    private void associate(Long chatId, String rawCode, ChatState state, BotMessenger messenger) {
        String code = rawCode == null ? "" : rawCode.trim().toUpperCase(Locale.ROOT);
        if (code.isEmpty()) {
            messenger.send(chatId, "⚠️ Envoyez le code d'association affiché dans Angular : /link CODE");
            return;
        }
        CustomerInfo customer;
        try {
            customer = bankApiClient.associateTelegram(code, chatId);
        } catch (BankApiException e) {
            messenger.send(chatId, "❌ " + e.getMessage());
            if (state == null) {
                ChatState retry = new ChatState(FlowStep.LINK_CODE);
                retry.resumeCreditAfterLink = false;
                states.putIfAbsent(chatId, retry);
            }
            return;
        }

        long customerId = customer.id() != null ? customer.id() : 0L;
        String customerName = safeName(customer.name(), customerId);
        boolean resumeCredit = state != null && state.resumeCreditAfterLink;

        linkService.link(chatId, customerId);
        states.remove(chatId);
        messenger.sendWithButtons(chatId,
                "✅ Compte lié avec succès !\n\n"
                        + "👤 Client : " + customerName + " (#" + customerId + ")\n"
                        + "Vous pouvez maintenant demander un crédit ou consulter vos demandes.",
                mainMenuButtons());
        if (resumeCredit) {
            startCredit(chatId, messenger);
        }
    }

    private void unlink(Long chatId, BotMessenger messenger) {
        boolean wasLinked = linkService.isLinked(chatId);
        try {
            bankApiClient.unlinkTelegram(chatId);
        } catch (BankApiException e) {
            if (!wasLinked) {
                messenger.send(chatId, "ℹ️ Aucun compte client n'était lié à ce Telegram.");
                return;
            }
            messenger.send(chatId, "⚠️ Impossible de dissocier côté serveur : " + e.getMessage());
        }
        linkService.unlink(chatId);
        states.remove(chatId);
        if (wasLinked) {
            messenger.send(chatId, "🔓 Votre compte Telegram a été dissocié du compte client.\n"
                    + "Tapez /link CODE pour le relier à nouveau.");
        } else {
            messenger.send(chatId, "ℹ️ Aucun compte client n'était lié à ce Telegram.");
        }
    }

    // ------------------------------------------------------------------ credit request flow

    private void startCredit(Long chatId, BotMessenger messenger) {
        Optional<Long> linked = linkService.getCustomerId(chatId);
        if (linked.isEmpty()) {
            // The bot may have restarted and lost its local cache: ask the backend using telegramUserId.
            try {
                CustomerInfo customer = bankApiClient.getTelegramLink(chatId);
                if (customer != null && customer.id() != null) {
                    linkService.link(chatId, customer.id());
                    linked = Optional.of(customer.id());
                }
            } catch (BankApiException ignored) {
                // Not linked in backend either -> start the association flow.
            }
        }
        if (linked.isEmpty()) {
            ChatState state = new ChatState(FlowStep.LINK_CODE);
            state.resumeCreditAfterLink = true;
            states.put(chatId, state);
            sendLinkInstructions(chatId, messenger,
                    "🔐 Pour demander un crédit, associez d'abord votre compte Telegram à votre compte E-Bank.\n\n");
            return;
        }

        long customerId = linked.get();
        String customerName = "Client #" + customerId;
        try {
            CustomerInfo customer = bankApiClient.getTelegramLink(chatId);
            if (customer != null && customer.name() != null && !customer.name().isBlank()) {
                customerName = customer.name();
            }
        } catch (BankApiException e) {
            linkService.unlink(chatId);
            ChatState state = new ChatState(FlowStep.LINK_CODE);
            state.resumeCreditAfterLink = true;
            states.put(chatId, state);
            sendLinkInstructions(chatId, messenger,
                    "🔐 Votre association n'est plus valide. Associez à nouveau votre compte Telegram.\n\n");
            return;
        }

        ChatState state = new ChatState(FlowStep.ASK_AMOUNT);
        state.customerId = customerId;
        state.customerName = customerName;
        states.put(chatId, state);

        messenger.send(chatId, "Bonjour " + customerName + " ! 👋\n\n"
                + "💳 Quel montant souhaitez-vous emprunter ? (entre 100 et 10 000 000 MAD)\n"
                + "Exemple : 50000\n(/cancel pour annuler)");
    }

    private void handleConfirmCallback(Long chatId, BotMessenger messenger) {
        ChatState state = states.get(chatId);
        if (state == null || state.step != FlowStep.CONFIRM) {
            messenger.send(chatId, "Aucune demande en attente de confirmation. Tapez /credit pour commencer.");
            return;
        }
        synchronized (state) {
            if (states.get(chatId) != state) {
                return;
            }
            submitCredit(chatId, state, messenger);
        }
    }

    private void handleStateInput(Long chatId, String text, ChatState state, BotMessenger messenger) {
        switch (state.step) {
            case LINK_CODE -> associate(chatId, text, state, messenger);
            case ASK_AMOUNT -> handleAmount(chatId, text, state, messenger);
            case ASK_DURATION -> handleDuration(chatId, text, state, messenger);
            case CONFIRM -> {
                if (isConfirmation(text)) {
                    submitCredit(chatId, state, messenger);
                } else if (isCancellation(text)) {
                    cancel(chatId, messenger);
                } else {
                    messenger.sendWithButtons(chatId,
                            "Veuillez confirmer explicitement votre demande avec le bouton ✅ Confirmer "
                                    + "ou en répondant « oui ». Répondez « non » pour annuler.",
                            confirmationButtons());
                }
            }
        }
    }

    private void handleAmount(Long chatId, String text, ChatState state, BotMessenger messenger) {
        BigDecimal amount = parseAmount(text);
        if (amount == null) {
            messenger.send(chatId, "⚠️ Montant invalide. Saisissez un nombre positif, par exemple : 50000 ou 50000,50");
            return;
        }
        if (amount.compareTo(MIN_AMOUNT) < 0 || amount.compareTo(MAX_AMOUNT) > 0) {
            messenger.send(chatId, "⚠️ Le montant doit être compris entre 100 et 10 000 000 MAD. Réessayez :");
            return;
        }
        state.amount = amount.setScale(2, RoundingMode.HALF_UP);
        state.step = FlowStep.ASK_DURATION;
        messenger.send(chatId, "💰 Montant : " + formatMoney(state.amount) + " MAD\n\n"
                + "📅 Sur combien de mois souhaitez-vous rembourser ? (entre 6 et 360 mois)\n"
                + "Exemple : 36");
    }

    private void handleDuration(Long chatId, String text, ChatState state, BotMessenger messenger) {
        String cleaned = text.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
        cleaned = cleaned.replaceAll("\\s*mois$", "").trim();
        if (!cleaned.matches("\\d{1,4}")) {
            messenger.send(chatId, "⚠️ Durée invalide. Saisissez un nombre de mois entre 6 et 360 (ex. 36).");
            return;
        }
        int duration = Integer.parseInt(cleaned);
        if (duration < MIN_DURATION || duration > MAX_DURATION) {
            messenger.send(chatId, "⚠️ La durée doit être comprise entre 6 et 360 mois. Réessayez :");
            return;
        }
        state.durationMonths = duration;
        state.step = FlowStep.CONFIRM;
        sendSummary(chatId, state, messenger);
    }

    private void sendSummary(Long chatId, ChatState state, BotMessenger messenger) {
        long customerId = state.customerId != null
                ? state.customerId
                : linkService.getCustomerId(chatId).orElse(0L);
        String summary = """
                Voici le récapitulatif de votre demande :

                👤 Client : %s (#%d)
                💰 Montant : %s MAD
                📅 Durée : %d mois

                Voulez-vous confirmer cette demande ?""".formatted(
                safeName(state.customerName, customerId),
                customerId,
                formatMoney(state.amount),
                state.durationMonths);
        messenger.sendWithButtons(chatId, summary, confirmationButtons());
    }

    private void submitCredit(Long chatId, ChatState state, BotMessenger messenger) {
        if (state.amount == null || state.durationMonths == null) {
            states.remove(chatId);
            messenger.send(chatId, "⚠️ La demande est incomplète. Tapez /credit pour recommencer.");
            return;
        }
        // Nothing is sent to the credit microservice before this point: this method is only called
        // after an explicit confirmation (button click or typed "oui").
        states.remove(chatId);
        try {
            CreditRequestInfo created = bankApiClient.submitTelegramCredit(new TelegramCreditPayload(
                    chatId,
                    state.amount,
                    state.durationMonths,
                    null,
                    null));
            String reference = created.reference() != null ? created.reference() : "#" + created.id();
            String status = created.status() != null ? created.status() : "PENDING";
            String createdLine = formatCreatedAt(created.createdAt());
            String message = "✅ Demande enregistrée\n\n"
                    + "Votre référence : " + reference + "\n"
                    + "📌 Statut : " + statusWithLabel(status) + "\n"
                    + "👤 Client : " + safeName(state.customerName, state.customerId != null ? state.customerId : 0L)
                    + " (#" + (state.customerId != null ? state.customerId : "?") + ")\n"
                    + "💰 Montant : " + formatMoney(state.amount) + " MAD\n"
                    + "📅 Durée : " + state.durationMonths + " mois"
                    + (createdLine.isEmpty() ? "" : "\n" + createdLine)
                    + "\n\nVotre demande est en attente de traitement. Un conseiller va l'examiner ; "
                    + "suivez son statut avec /mycredits.";
            messenger.sendWithButtons(chatId, message, mainMenuButtons());
        } catch (BankApiException e) {
            messenger.send(chatId, "❌ La demande n'a pas pu être enregistrée : " + e.getMessage()
                    + "\n\nTapez /credit pour réessayer.");
        }
    }

    private void cancel(Long chatId, BotMessenger messenger) {
        if (states.remove(chatId) != null) {
            messenger.send(chatId, "❌ Opération annulée. Aucune demande n'a été enregistrée.\n\n"
                    + "Tapez /credit pour recommencer ou /help pour voir les commandes.");
        } else {
            messenger.send(chatId, "Aucune opération en cours. Tapez /help pour voir les commandes.");
        }
    }

    // ------------------------------------------------------------------ client's requests

    private void showMyCredits(Long chatId, BotMessenger messenger) {
        if (linkService.getCustomerId(chatId).isEmpty()) {
            try {
                CustomerInfo customer = bankApiClient.getTelegramLink(chatId);
                if (customer != null && customer.id() != null) {
                    linkService.link(chatId, customer.id());
                }
            } catch (BankApiException ignored) {
                // handled below
            }
        }
        if (linkService.getCustomerId(chatId).isEmpty()) {
            messenger.send(chatId, "🔐 Aucun compte bancaire n'est lié à ce Telegram.\n"
                    + "Cliquez sur « Associer Telegram » dans Angular puis envoyez /link CODE.");
            return;
        }

        List<CreditRequestInfo> credits;
        try {
            credits = bankApiClient.getTelegramCredits(chatId);
        } catch (BankApiException e) {
            messenger.send(chatId, "⚠️ Impossible de récupérer vos demandes : " + e.getMessage());
            return;
        }
        if (credits.isEmpty()) {
            messenger.send(chatId, "📄 Vous n'avez aucune demande de crédit pour le moment.\n"
                    + "Tapez /credit pour en créer une.");
            return;
        }

        StringBuilder message = new StringBuilder("📄 Vos demandes de crédit (" + credits.size() + ") :\n");
        for (CreditRequestInfo credit : credits) {
            String reference = credit.reference() != null ? credit.reference() : "#" + credit.id();
            message.append("\n🆔 ").append(reference)
                    .append(" — ").append(typeLabel(credit.creditType())).append("\n");
            message.append("💰 ").append(formatMoney(credit.amount() != null ? credit.amount() : BigDecimal.ZERO))
                    .append(" MAD · ").append(credit.durationMonths()).append(" mois\n");
            message.append("📌 Statut : ").append(statusWithLabel(credit.status())).append("\n");
            String createdAt = formatDateTime(credit.createdAt());
            if (createdAt != null) {
                message.append("📅 Soumise le : ").append(createdAt).append("\n");
            }
            if (credit.purpose() != null && !credit.purpose().isBlank()) {
                message.append("🎯 ").append(credit.purpose()).append("\n");
            }
            if (credit.advisorComment() != null && !credit.advisorComment().isBlank()) {
                message.append("💬 ").append(credit.advisorComment()).append("\n");
            }
        }
        messenger.send(chatId, message.toString().trim());
    }

    // ------------------------------------------------------------------ helpers

    private BigDecimal parseAmount(String text) {
        String cleaned = text.trim()
                .replace("\u00A0", "")
                .replace("\u202F", "")
                .replace(" ", "")
                .replace(",", ".");
        if (!cleaned.matches("\\d{1,8}(\\.\\d{1,2})?")) {
            return null;
        }
        try {
            return new BigDecimal(cleaned);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private boolean isConfirmation(String text) {
        return matchesAnyWord(text, CONFIRM_WORDS);
    }

    private boolean isCancellation(String text) {
        return matchesAnyWord(text, CANCEL_WORDS);
    }

    private boolean matchesAnyWord(String text, Set<String> words) {
        String normalized = normalize(text).replace("'", " ");
        if (words.contains(normalized)) {
            return true;
        }
        for (String word : normalized.split("[^a-z]+")) {
            if (words.contains(word)) {
                return true;
            }
        }
        return false;
    }

    private String formatMoney(BigDecimal amount) {
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.ROOT);
        symbols.setGroupingSeparator(' ');
        symbols.setDecimalSeparator(',');
        DecimalFormat format = new DecimalFormat("#,##0.00", symbols);
        return format.format(amount != null ? amount : BigDecimal.ZERO);
    }

    private String formatCreatedAt(String createdAt) {
        String formatted = formatDateTime(createdAt);
        return formatted != null ? "📅 Soumise le : " + formatted : "";
    }

    private String formatDateTime(String isoDateTime) {
        if (isoDateTime == null || isoDateTime.isBlank()) {
            return null;
        }
        try {
            return LocalDateTime.parse(isoDateTime).format(DISPLAY_DATE_TIME);
        } catch (DateTimeParseException e) {
            return isoDateTime;
        }
    }

    private String safeName(String name, long customerId) {
        return (name != null && !name.isBlank()) ? name : "Client #" + customerId;
    }

    private String statusWithLabel(String status) {
        if (status == null) {
            return "PENDING (En attente)";
        }
        return switch (status) {
            case "PENDING" -> "PENDING (En attente)";
            case "APPROVED" -> "APPROVED (Acceptée)";
            case "REJECTED" -> "REJECTED (Refusée)";
            default -> status;
        };
    }

    private String typeLabel(String creditType) {
        if (creditType == null) {
            return "Crédit";
        }
        return switch (creditType) {
            case "PERSONAL" -> "Crédit personnel";
            case "AUTO" -> "Crédit auto";
            case "MORTGAGE" -> "Crédit immobilier";
            case "BUSINESS" -> "Crédit professionnel";
            default -> creditType;
        };
    }

    private static String normalize(String value) {
        String decomposed = Normalizer.normalize(value.trim().toLowerCase(Locale.ROOT), Normalizer.Form.NFD);
        return decomposed.replaceAll("\\p{M}+", "");
    }

    private enum FlowStep {
        LINK_CODE,
        ASK_AMOUNT,
        ASK_DURATION,
        CONFIRM
    }

    private static final class ChatState {
        private FlowStep step;
        private boolean resumeCreditAfterLink;
        private Long customerId;
        private String customerName;
        private BigDecimal amount;
        private Integer durationMonths;

        private ChatState(FlowStep step) {
            this.step = step;
        }
    }
}
