package net.chaimae.creditservice.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record TelegramAssociationRequest(

        @NotBlank(message = "Le code d'association est obligatoire")
        @Size(max = 16, message = "Code d'association invalide")
        String code,

        @NotNull(message = "L'identifiant Telegram est obligatoire")
        @Positive(message = "L'identifiant Telegram doit être positif")
        Long telegramUserId
) {
}
