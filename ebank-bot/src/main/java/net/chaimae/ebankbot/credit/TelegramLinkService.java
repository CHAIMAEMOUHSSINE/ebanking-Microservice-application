package net.chaimae.ebankbot.credit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Links a Telegram chat to a bank customer (Customer-Service id).
 * Links are kept in memory and persisted to a simple properties file.
 */
@Service
public class TelegramLinkService {

    private static final Logger log = LoggerFactory.getLogger(TelegramLinkService.class);

    private final Map<Long, Long> chatToCustomer = new ConcurrentHashMap<>();
    private final Path storagePath;

    public TelegramLinkService(
            @Value("${ebank.telegram.link-file:data/telegram-links.properties}") String linkFile) {
        this.storagePath = Path.of(linkFile);
        load();
    }

    public Optional<Long> getCustomerId(Long chatId) {
        return Optional.ofNullable(chatToCustomer.get(chatId));
    }

    public boolean isLinked(Long chatId) {
        return chatToCustomer.containsKey(chatId);
    }

    public void link(Long chatId, Long customerId) {
        chatToCustomer.put(chatId, customerId);
        save();
    }

    public void unlink(Long chatId) {
        if (chatToCustomer.remove(chatId) != null) {
            save();
        }
    }

    private void load() {
        if (!Files.exists(storagePath)) {
            return;
        }
        Properties properties = new Properties();
        try (Reader reader = Files.newBufferedReader(storagePath)) {
            properties.load(reader);
            for (String key : properties.stringPropertyNames()) {
                try {
                    chatToCustomer.put(Long.parseLong(key.trim()), Long.parseLong(properties.getProperty(key).trim()));
                } catch (NumberFormatException ignored) {
                    log.warn("Ignoring invalid Telegram link entry: {}={}", key, properties.getProperty(key));
                }
            }
        } catch (IOException e) {
            log.warn("Could not load Telegram links from {}", storagePath, e);
        }
    }

    private synchronized void save() {
        Properties properties = new Properties();
        chatToCustomer.forEach((chatId, customerId) ->
                properties.setProperty(String.valueOf(chatId), String.valueOf(customerId)));
        try {
            Path parent = storagePath.toAbsolutePath().getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            try (Writer writer = Files.newBufferedWriter(storagePath)) {
                properties.store(writer, "Telegram chatId -> customerId links");
            }
        } catch (IOException e) {
            log.warn("Could not persist Telegram links to {}", storagePath, e);
        }
    }
}
