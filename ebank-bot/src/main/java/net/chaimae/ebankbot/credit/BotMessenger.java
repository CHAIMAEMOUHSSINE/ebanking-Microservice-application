package net.chaimae.ebankbot.credit;

import java.util.List;
import java.util.stream.Collectors;

public interface BotMessenger {

    void send(Long chatId, String text);

    default void sendWithButtons(Long chatId, String text, List<List<BotButton>> buttons) {
        String renderedButtons = buttons.stream()
                .flatMap(List::stream)
                .map(button -> "[" + button.text() + "]")
                .collect(Collectors.joining(" "));
        send(chatId, text + "\n\n" + renderedButtons);
    }
}
