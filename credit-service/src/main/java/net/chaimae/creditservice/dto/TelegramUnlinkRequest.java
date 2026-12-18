package net.chaimae.creditservice.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record TelegramUnlinkRequest(
        @NotNull(message = "L'identifiant Telegram est obligatoire")
        @Positive(message = "L'identifiant Telegram doit être positif")
        Long telegramUserId
) {
}
