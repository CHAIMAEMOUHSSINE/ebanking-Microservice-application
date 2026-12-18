package net.chaimae.creditservice.dto;

import java.time.LocalDateTime;

public record TelegramAssociationCodeResponse(
        String code,
        LocalDateTime expiresAt,
        String botUsername,
        String deepLink
) {
}
