package net.chaimae.creditservice.dto;

import java.time.LocalDateTime;

public record TelegramLinkStatusResponse(
        boolean linked,
        Long customerId,
        String customerName,
        String email,
        Long telegramUserId,
        LocalDateTime linkedAt
) {
}
