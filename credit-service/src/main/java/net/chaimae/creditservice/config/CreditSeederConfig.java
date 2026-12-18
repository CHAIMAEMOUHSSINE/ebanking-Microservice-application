package net.chaimae.creditservice.config;

import net.chaimae.creditservice.entities.CreditRequest;
import net.chaimae.creditservice.entities.CreditSource;
import net.chaimae.creditservice.entities.CreditStatus;
import net.chaimae.creditservice.entities.CreditType;
import net.chaimae.creditservice.repository.CreditRequestRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

@Configuration
@ConditionalOnProperty(name = "credit.seed.enabled", havingValue = "true", matchIfMissing = true)
public class CreditSeederConfig {

    @Bean
    CommandLineRunner seedCreditRequests(CreditRequestRepository repository) {
        return args -> {
            if (repository.count() > 0) {
                return;
            }
            LocalDateTime now = LocalDateTime.now();
            List<CreditRequest> requests = List.of(
                    CreditRequest.builder()
                            .customerId(1L).customerName("Chaimae")
                            .creditType(CreditType.PERSONAL)
                            .amount(new BigDecimal("50000.00"))
                            .durationMonths(24)
                            .purpose("Achat de matériel informatique")
                            .status(CreditStatus.PENDING)
                            .source(CreditSource.WEB)
                            .createdAt(now.minusDays(2)).updatedAt(now.minusDays(2))
                            .build(),
                    CreditRequest.builder()
                            .customerId(2L).customerName("Halima")
                            .creditType(CreditType.AUTO)
                            .amount(new BigDecimal("120000.00"))
                            .durationMonths(48)
                            .purpose("Achat d'une voiture")
                            .status(CreditStatus.APPROVED)
                            .source(CreditSource.TELEGRAM)
                            .advisorName("Conseiller")
                            .advisorComment("Dossier conforme")
                            .createdAt(now.minusDays(4)).updatedAt(now.minusDays(1))
                            .decidedAt(now.minusDays(1))
                            .build(),
                    CreditRequest.builder()
                            .customerId(3L).customerName("Latifa")
                            .creditType(CreditType.MORTGAGE)
                            .amount(new BigDecimal("350000.00"))
                            .durationMonths(180)
                            .purpose("Achat d'un appartement")
                            .status(CreditStatus.REJECTED)
                            .source(CreditSource.WEB)
                            .advisorName("Conseiller")
                            .advisorComment("Capacité d'endettement insuffisante")
                            .createdAt(now.minusDays(6)).updatedAt(now.minusDays(3))
                            .decidedAt(now.minusDays(3))
                            .build(),
                    CreditRequest.builder()
                            .customerId(4L).customerName("salma")
                            .creditType(CreditType.PERSONAL)
                            .amount(new BigDecimal("30000.00"))
                            .durationMonths(12)
                            .purpose("Travaux de rénovation")
                            .status(CreditStatus.PENDING)
                            .source(CreditSource.TELEGRAM)
                            .createdAt(now.minusHours(5)).updatedAt(now.minusHours(5))
                            .build()
            );
            for (CreditRequest request : requests) {
                CreditRequest saved = repository.save(request);
                saved.setReference(String.format(Locale.ROOT, "CR-%d-%03d",
                        saved.getCreatedAt().getYear(), saved.getId()));
                repository.save(saved);
            }
        };
    }
}
