package net.chaimae.creditservice.dto;

public record CreditStatisticsResponse(
        long total,
        long pending,
        long approved,
        long rejected,
        long decidedCount,
        double averageDecisionDays
) {
}
