package net.chaimae.creditservice.dto;

/**
 * Kafka event payload for credit request lifecycle notifications.
 * eventType is either "CreditRequestCreated" or "CreditRequestDecided".
 */
public record CreditEvent(
        String eventId,
        String eventType,
        String reference,
        Long creditRequestId,
        String clientId,
        Long customerId,
        String customerName,
        java.math.BigDecimal amount,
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
