package net.chaimae.notificationservice.dto;

import java.math.BigDecimal;

/**
 * Kafka event emitted by credit-service.
 * eventType is "CreditRequestCreated" or "CreditRequestDecided".
 */
public record CreditEvent(
        String eventId,
        String eventType,
        String reference,
        Long creditRequestId,
        String clientId,
        Long customerId,
        String customerName,
        BigDecimal amount,
        Integer durationMonths,
        String creditType,
        String purpose,
        String channel,
        String status,
        String advisorName,
        String advisorComment,
        String decidedAt,
        String createdAt,
        String occurredAt
) {
}
