package net.chaimae.ebankbot.credit;

import java.math.BigDecimal;

/**
 * Payload sent to the internal credit endpoint after the user explicitly confirmed.
 * The client is never sent here: credit-service resolves it from telegramUserId.
 */
public record TelegramCreditPayload(
        Long telegramUserId,
        BigDecimal amount,
        Integer durationMonths,
        String creditType,
        String purpose
) {
}
