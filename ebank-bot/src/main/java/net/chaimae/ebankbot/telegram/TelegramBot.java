package net.chaimae.ebankbot.telegram;

import jakarta.annotation.PostConstruct;


import net.chaimae.ebankbot.agents.EbankAIAgent;
import net.chaimae.ebankbot.credit.BotButton;
import net.chaimae.ebankbot.credit.BotMessenger;
import net.chaimae.ebankbot.credit.CreditBotFlow;
import net.chaimae.ebankbot.credit.TelegramLinkService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.content.Media;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.stereotype.Component;
import org.springframework.util.MimeTypeUtils;
import org.telegram.telegrambots.bots.TelegramLongPollingBot;
import org.telegram.telegrambots.meta.TelegramBotsApi;
import org.telegram.telegrambots.meta.api.methods.ActionType;
import org.telegram.telegrambots.meta.api.methods.AnswerCallbackQuery;
import org.telegram.telegrambots.meta.api.methods.GetFile;
import org.telegram.telegrambots.meta.api.methods.send.SendChatAction;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.objects.CallbackQuery;
import org.telegram.telegrambots.meta.api.objects.Message;
import org.telegram.telegrambots.meta.api.objects.PhotoSize;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardButton;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import org.telegram.telegrambots.updatesreceivers.DefaultBotSession;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

@Component
public class TelegramBot extends TelegramLongPollingBot implements BotMessenger {

    private static final Logger log = LoggerFactory.getLogger(TelegramBot.class);

    @Value("${telegram.token}")
    private String token;

    @Value("${telegram.enabled:true}")
    private boolean telegramEnabled;

    private final EbankAIAgent agent;
    private final CreditBotFlow creditBotFlow;
    private final TelegramLinkService telegramLinkService;

    public TelegramBot(EbankAIAgent agent, CreditBotFlow creditBotFlow, TelegramLinkService telegramLinkService) {
        this.agent = agent;
        this.creditBotFlow = creditBotFlow;
        this.telegramLinkService = telegramLinkService;
    }

    @PostConstruct
    public void registerTelegramBot() {
        if (!telegramEnabled) {
            log.info("Enregistrement Telegram désactivé (telegram.enabled=false).");
            return;
        }
        try {
            TelegramBotsApi api = new TelegramBotsApi(DefaultBotSession.class);
            api.registerBot(this);
        } catch (TelegramApiException e) {
            throw new RuntimeException("Impossible d'enregistrer le bot Telegram : vérifiez telegram.token ("
                    + e.getMessage() + ")", e);
        }
    }

    @Override
    public void onUpdateReceived(Update telegramRequest) {
        if (telegramRequest.hasCallbackQuery()) {
            handleCallbackQuery(telegramRequest.getCallbackQuery());
            return;
        }
        if (!telegramRequest.hasMessage()) return;

        Message message = telegramRequest.getMessage();
        Long chatId = message.getChatId();

        try {
            // Credit / linking commands and guided conversations are handled deterministically.
            if (!message.hasPhoto() && message.getText() != null
                    && creditBotFlow.handleMessage(chatId, message.getText(), this)) {
                return;
            }

            String messageText = message.getText();
            String caption = null;
            List<Media> mediaList = new ArrayList<>();

            if (message.hasPhoto()) {
                caption = message.getCaption() != null
                        ? message.getCaption()
                        : "What do you see in this image?";

                // Telegram envoie plusieurs tailles : la dernière = meilleure résolution
                List<PhotoSize> photos = message.getPhoto();
                PhotoSize best = photos.get(photos.size() - 1);

                org.telegram.telegrambots.meta.api.objects.File tgFile =
                        execute(new GetFile(best.getFileId()));

                try (InputStream in = downloadFileAsStream(tgFile)) {
                    byte[] bytes = in.readAllBytes();
                    mediaList.add(new Media(MimeTypeUtils.IMAGE_JPEG, new ByteArrayResource(bytes)));
                }
            }

            String query = messageText != null ? messageText : caption;
            if (query == null) return; // sticker, audio, etc. : on ignore

            // Give the assistant the Telegram user id and the linked bank client (if any).
            // The AI uses telegramUserId to call submit_credit_request; the backend resolves the client.
            String linkedClientContext = telegramLinkService.getCustomerId(chatId)
                    .map(customerId -> "[Contexte Telegram : telegramUserId=" + chatId
                            + ". Conversation liée au client #" + customerId
                            + ". Utilise customerId=" + customerId
                            + " pour les questions sur ses comptes, ses demandes ou ses crédits.]\n")
                    .orElse("[Contexte Telegram : telegramUserId=" + chatId
                            + ". Conversation non liée à un client : pour créer un crédit, invite l'utilisateur à associer son compte via Angular puis /link CODE.]\n");

            UserMessage userMessage = UserMessage.builder()
                    .text(linkedClientContext + query)
                    .media(mediaList)
                    .build();

            sendTypingQuestion(chatId);
            String answer = agent.chat("telegram-" + chatId, new Prompt(userMessage));
            sendTextMessage(chatId, answer);

        } catch (Exception e) {
            e.printStackTrace();
            try {
                sendTextMessage(chatId, "Désolé, une erreur est survenue. Réessaie dans un instant.");
            } catch (Exception ignored) {
            }
        }
    }

    private void handleCallbackQuery(CallbackQuery callbackQuery) {
        try {
            AnswerCallbackQuery answer = new AnswerCallbackQuery();
            answer.setCallbackQueryId(callbackQuery.getId());
            execute(answer);
        } catch (TelegramApiException ignored) {
        }
        if (callbackQuery.getMessage() == null) return;

        Long chatId = callbackQuery.getMessage().getChatId();
        try {
            if (!creditBotFlow.handleCallback(chatId, callbackQuery.getData(), this)) {
                sendTextMessage(chatId, "Action non reconnue. Tapez /help pour voir les commandes.");
            }
        } catch (Exception e) {
            e.printStackTrace();
            try {
                sendTextMessage(chatId, "Désolé, une erreur est survenue. Réessaie dans un instant.");
            } catch (Exception ignored) {
            }
        }
    }

    @Override
    public void send(Long chatId, String text) {
        sendTextMessage(chatId, text);
    }

    @Override
    public void sendWithButtons(Long chatId, String text, List<List<BotButton>> buttons) {
        List<List<InlineKeyboardButton>> rows = new ArrayList<>();
        for (List<BotButton> row : buttons) {
            List<InlineKeyboardButton> keyboardRow = new ArrayList<>();
            for (BotButton button : row) {
                InlineKeyboardButton inlineButton = new InlineKeyboardButton();
                inlineButton.setText(button.text());
                inlineButton.setCallbackData(button.callbackData());
                keyboardRow.add(inlineButton);
            }
            rows.add(keyboardRow);
        }
        InlineKeyboardMarkup markup = new InlineKeyboardMarkup();
        markup.setKeyboard(rows);

        SendMessage sendMessage = new SendMessage();
        sendMessage.setChatId(chatId.toString());
        sendMessage.setText(text);
        sendMessage.setReplyMarkup(markup);
        try {
            execute(sendMessage);
        } catch (TelegramApiException e) {
            throw new RuntimeException(e);
        }
    }

    public void sendTypingQuestion(Long chatId) {
        SendChatAction sendChatAction = new SendChatAction();
        sendChatAction.setChatId(chatId.toString());
        sendChatAction.setAction(ActionType.TYPING);
        try {
            execute(sendChatAction);
        } catch (TelegramApiException e) {
            throw new RuntimeException(e);
        }
    }

    public void sendTextMessage(Long chatId, String text) {
        SendMessage sendMessage = new SendMessage();
        sendMessage.setChatId(chatId.toString());
        sendMessage.setText(text);
        try {
            execute(sendMessage);
        } catch (TelegramApiException e) {
            throw new RuntimeException(e);
        }
    }

    @Override
    public String getBotUsername() {
        return "Ebank004bot";
    }

    @Override
    public String getBotToken() {
        return token;
    }
}
