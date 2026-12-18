package net.chaimae.ebankbot.credit;

import java.math.BigDecimal;

public record CreditRequestInfo(
        Long id,
        String reference,
        Long customerId,
        String customerName,
        String creditType,
        BigDecimal amount,
        Integer durationMonths,
        String purpose,
        String status,
        String source,
        String createdAt,
        String updatedAt,
        String advisorName,
        String advisorComment,
        String decidedAt
) {
}
