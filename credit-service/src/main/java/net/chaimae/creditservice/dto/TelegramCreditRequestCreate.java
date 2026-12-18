package net.chaimae.creditservice.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import net.chaimae.creditservice.entities.CreditType;

import java.math.BigDecimal;

/**
 * Payload received from the Telegram bot. The client is resolved from the
 * telegramUserId association recorded in the backend, never sent by the bot.
 */
public record TelegramCreditRequestCreate(

        @NotNull(message = "L'identifiant Telegram est obligatoire")
        @Positive(message = "L'identifiant Telegram doit être positif")
        Long telegramUserId,

        @NotNull(message = "Le montant est obligatoire")
        @DecimalMin(value = "100.0", message = "Le montant doit être au moins 100 MAD")
        @DecimalMax(value = "10000000.0", message = "Le montant ne peut pas dépasser 10 000 000 MAD")
        @Digits(integer = 10, fraction = 2, message = "Le montant doit avoir au maximum 2 décimales")
        BigDecimal amount,

        @NotNull(message = "La durée est obligatoire")
        @Min(value = 6, message = "La durée minimale est de 6 mois")
        @Max(value = 360, message = "La durée maximale est de 360 mois")
        Integer durationMonths,

        CreditType creditType,

        @Size(max = 255, message = "L'objet ne peut pas dépasser 255 caractères")
        String purpose
) {
}
