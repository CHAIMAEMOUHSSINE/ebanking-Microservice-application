package net.chaimae.creditservice.service;

import net.chaimae.creditservice.client.CustomerClient;
import net.chaimae.creditservice.dto.ClientCreditRequestCreate;
import net.chaimae.creditservice.dto.CreditDecisionRequest;
import net.chaimae.creditservice.dto.CreditEvent;
import net.chaimae.creditservice.dto.CreditRequestCreate;
import net.chaimae.creditservice.dto.CreditRequestUpdate;
import net.chaimae.creditservice.dto.CreditStatisticsResponse;
import net.chaimae.creditservice.dto.CustomerDto;
import net.chaimae.creditservice.dto.TelegramCreditRequestCreate;
import net.chaimae.creditservice.entities.CreditRequest;
import net.chaimae.creditservice.entities.CreditSource;
import net.chaimae.creditservice.entities.CreditStatus;
import net.chaimae.creditservice.entities.CreditType;
import net.chaimae.creditservice.entities.TelegramLink;
import net.chaimae.creditservice.exceptions.BusinessRuleException;
import net.chaimae.creditservice.exceptions.ResourceNotFoundException;
import net.chaimae.creditservice.repository.CreditRequestRepository;
import net.chaimae.creditservice.repository.TelegramLinkRepository;
import net.chaimae.creditservice.security.AuthenticatedUser;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

@Service
public class CreditService {

    private static final String DEFAULT_ADVISOR = "Conseiller";
    private static final String DEFAULT_PURPOSE = "Demande de crédit";

    private final CreditRequestRepository creditRequestRepository;
    private final CustomerClient customerClient;
    private final TelegramLinkRepository telegramLinkRepository;
    private final ApplicationEventPublisher eventPublisher;

    public CreditService(CreditRequestRepository creditRequestRepository,
                         CustomerClient customerClient,
                         TelegramLinkRepository telegramLinkRepository,
                         ApplicationEventPublisher eventPublisher) {
        this.creditRequestRepository = creditRequestRepository;
        this.customerClient = customerClient;
        this.telegramLinkRepository = telegramLinkRepository;
        this.eventPublisher = eventPublisher;
    }

    public List<CreditRequest> getCredits(CreditStatus status, Long customerId) {
        if (customerId != null && status != null) {
            return creditRequestRepository.findByCustomerIdAndStatusOrderByCreatedAtDescIdDesc(customerId, status);
        }
        if (customerId != null) {
            return creditRequestRepository.findByCustomerIdOrderByCreatedAtDescIdDesc(customerId);
        }
        if (status != null) {
            return creditRequestRepository.findByStatusOrderByCreatedAtDescIdDesc(status);
        }
        return creditRequestRepository.findAllByOrderByCreatedAtDescIdDesc();
    }

    public CreditRequest getCreditById(Long id) {
        return creditRequestRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Demande de crédit introuvable avec l'id " + id));
    }

    public CreditRequest getCreditById(Long id, AuthenticatedUser user) {
        CreditRequest creditRequest = getCreditById(id);
        assertCanView(creditRequest, user);
        return creditRequest;
    }

    public CreditRequest getCreditByReference(String reference, AuthenticatedUser user) {
        CreditRequest creditRequest = creditRequestRepository.findByReference(reference)
                .orElseThrow(() -> new ResourceNotFoundException("Demande de crédit introuvable avec la référence " + reference));
        assertCanView(creditRequest, user);
        return creditRequest;
    }

    public List<CreditRequest> getCreditsByCustomer(Long customerId) {
        return creditRequestRepository.findByCustomerIdOrderByCreatedAtDescIdDesc(customerId);
    }

    public List<CreditRequest> getCreditsByCustomer(Long customerId, AuthenticatedUser user) {
        if (!user.isAdvisor() && !Objects.equals(user.customerId(), customerId)) {
            throw new AccessDeniedException("Vous n'êtes pas autorisé à consulter les demandes d'un autre client.");
        }
        return getCreditsByCustomer(customerId);
    }

    @Transactional
    public CreditRequest createCredit(CreditRequestCreate request) {
        CustomerDto customer = customerClient.getCustomer(request.customerId());
        LocalDateTime now = LocalDateTime.now();

        String customerName = (customer.name() != null && !customer.name().isBlank())
                ? customer.name()
                : "Client #" + request.customerId();

        CreditRequest creditRequest = CreditRequest.builder()
                .customerId(request.customerId())
                .customerName(customerName)
                .creditType(request.creditType() != null ? request.creditType() : CreditType.PERSONAL)
                .amount(normalizeAmount(request.amount()))
                .durationMonths(request.durationMonths())
                .purpose(normalizePurpose(request.purpose()))
                .status(CreditStatus.PENDING)
                .source(request.source() != null ? request.source() : CreditSource.WEB)
                .createdAt(now)
                .updatedAt(now)
                .build();

        CreditRequest saved = creditRequestRepository.save(creditRequest);
        saved.setReference(buildReference(saved.getCreatedAt(), saved.getId()));
        saved = creditRequestRepository.save(saved);
        publishEvent(buildEvent(saved, "CreditRequestCreated"));
        return saved;
    }

    @Transactional
    public CreditRequest createCreditForClient(AuthenticatedUser user, ClientCreditRequestCreate request) {
        if (user == null || user.customerId() == null) {
            throw new AccessDeniedException("Aucun client E-Bank associé à ce compte.");
        }
        return createCredit(new CreditRequestCreate(
                user.customerId(),
                request.creditType(),
                request.amount(),
                request.durationMonths(),
                request.purpose(),
                CreditSource.WEB));
    }

    @Transactional
    public CreditRequest createCreditForTelegram(Long telegramUserId, TelegramCreditRequestCreate request) {
        TelegramLink link = telegramLinkRepository.findByTelegramUserId(telegramUserId)
                .orElseThrow(() -> new BusinessRuleException(HttpStatus.BAD_REQUEST,
                        "Ce compte Telegram n'est pas associé à un client E-Bank. Générez un code d'association dans Angular puis envoyez /link CODE au bot."));
        return createCredit(new CreditRequestCreate(
                link.getCustomerId(),
                request.creditType(),
                request.amount(),
                request.durationMonths(),
                request.purpose(),
                CreditSource.TELEGRAM));
    }

    @Transactional
    public CreditRequest updateCredit(Long id, CreditRequestUpdate request) {
        CreditRequest creditRequest = getCreditById(id);
        return applyUpdate(creditRequest, request);
    }

    @Transactional
    public CreditRequest updateCredit(Long id, CreditRequestUpdate request, AuthenticatedUser user) {
        CreditRequest creditRequest = getCreditById(id);
        assertOwnerOrAdvisor(creditRequest, user);
        return applyUpdate(creditRequest, request);
    }

    private CreditRequest applyUpdate(CreditRequest creditRequest, CreditRequestUpdate request) {
        ensurePending(creditRequest, "modifiée");
        if (request.creditType() != null) {
            creditRequest.setCreditType(request.creditType());
        }
        if (request.purpose() != null && !request.purpose().isBlank()) {
            creditRequest.setPurpose(request.purpose().trim());
        }
        creditRequest.setAmount(normalizeAmount(request.amount()));
        creditRequest.setDurationMonths(request.durationMonths());
        creditRequest.setUpdatedAt(LocalDateTime.now());
        return creditRequestRepository.save(creditRequest);
    }

    @Transactional
    public CreditRequest approveCredit(Long id, CreditDecisionRequest decision) {
        CreditRequest creditRequest = getCreditById(id);
        ensurePending(creditRequest, "traitée");

        LocalDateTime now = LocalDateTime.now();
        creditRequest.setStatus(CreditStatus.APPROVED);
        creditRequest.setAdvisorName(resolveAdvisorName(decision));
        creditRequest.setAdvisorComment(trimToNull(decision != null ? decision.comment() : null));
        creditRequest.setDecidedAt(now);
        creditRequest.setUpdatedAt(now);

        CreditRequest saved = creditRequestRepository.save(creditRequest);
        publishEvent(buildEvent(saved, "CreditRequestDecided"));
        return saved;
    }

    @Transactional
    public CreditRequest rejectCredit(Long id, CreditDecisionRequest decision) {
        CreditRequest creditRequest = getCreditById(id);
        ensurePending(creditRequest, "traitée");

        String comment = trimToNull(decision != null ? decision.comment() : null);
        if (comment == null) {
            throw new BusinessRuleException(HttpStatus.BAD_REQUEST, "Un motif de refus est obligatoire.");
        }

        LocalDateTime now = LocalDateTime.now();
        creditRequest.setStatus(CreditStatus.REJECTED);
        creditRequest.setAdvisorName(resolveAdvisorName(decision));
        creditRequest.setAdvisorComment(comment);
        creditRequest.setDecidedAt(now);
        creditRequest.setUpdatedAt(now);

        CreditRequest saved = creditRequestRepository.save(creditRequest);
        publishEvent(buildEvent(saved, "CreditRequestDecided"));
        return saved;
    }

    @Transactional
    public void deleteCredit(Long id) {
        CreditRequest creditRequest = getCreditById(id);
        creditRequestRepository.delete(creditRequest);
    }

    public CreditStatisticsResponse getStatistics(LocalDate from, LocalDate to) {
        List<CreditRequest> requests = creditRequestRepository.findAllByOrderByCreatedAtDescIdDesc().stream()
                .filter(request -> {
                    if (request.getCreatedAt() == null) {
                        return true;
                    }
                    LocalDate createdDate = request.getCreatedAt().toLocalDate();
                    if (from != null && createdDate.isBefore(from)) {
                        return false;
                    }
                    return to == null || !createdDate.isAfter(to);
                })
                .toList();

        long pending = requests.stream().filter(r -> r.getStatus() == CreditStatus.PENDING).count();
        long approved = requests.stream().filter(r -> r.getStatus() == CreditStatus.APPROVED).count();
        long rejected = requests.stream().filter(r -> r.getStatus() == CreditStatus.REJECTED).count();

        // Average decision time = sum(decisionDate - depositDate) / number of decided requests.
        // Pending requests are excluded from this calculation.
        List<CreditRequest> decided = requests.stream()
                .filter(r -> r.getStatus() != CreditStatus.PENDING && r.getDecidedAt() != null && r.getCreatedAt() != null)
                .toList();
        double averageDecisionDays = 0.0;
        if (!decided.isEmpty()) {
            long totalSeconds = 0L;
            for (CreditRequest request : decided) {
                long seconds = Duration.between(request.getCreatedAt(), request.getDecidedAt()).getSeconds();
                totalSeconds += Math.max(seconds, 0L);
            }
            double days = (double) totalSeconds / decided.size() / 86400.0;
            averageDecisionDays = BigDecimal.valueOf(days).setScale(2, RoundingMode.HALF_UP).doubleValue();
        }

        return new CreditStatisticsResponse(requests.size(), pending, approved, rejected, decided.size(), averageDecisionDays);
    }

    private void assertCanView(CreditRequest creditRequest, AuthenticatedUser user) {
        if (user != null && user.isAdvisor()) {
            return;
        }
        if (user != null && Objects.equals(user.customerId(), creditRequest.getCustomerId())) {
            return;
        }
        throw new AccessDeniedException("Vous n'êtes pas autorisé à consulter cette demande de crédit.");
    }

    private void assertOwnerOrAdvisor(CreditRequest creditRequest, AuthenticatedUser user) {
        if (user != null && (user.isAdvisor() || Objects.equals(user.customerId(), creditRequest.getCustomerId()))) {
            return;
        }
        throw new AccessDeniedException("Vous n'êtes pas autorisé à modifier cette demande de crédit.");
    }

    private void ensurePending(CreditRequest creditRequest, String action) {
        if (creditRequest.getStatus() != CreditStatus.PENDING) {
            throw new BusinessRuleException(HttpStatus.CONFLICT,
                    "Cette demande a déjà été traitée (statut : " + creditRequest.getStatus()
                            + ") et ne peut plus être " + action + ".");
        }
    }

    private BigDecimal normalizeAmount(BigDecimal amount) {
        return amount.setScale(2, RoundingMode.HALF_UP);
    }

    private String normalizePurpose(String purpose) {
        String trimmed = trimToNull(purpose);
        return trimmed != null ? trimmed : DEFAULT_PURPOSE;
    }

    private String resolveAdvisorName(CreditDecisionRequest decision) {
        if (decision == null) {
            return DEFAULT_ADVISOR;
        }
        String name = trimToNull(decision.advisorName());
        return name != null ? name : DEFAULT_ADVISOR;
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private String buildReference(LocalDateTime createdAt, Long id) {
        int year = (createdAt != null ? createdAt.getYear() : LocalDate.now().getYear());
        return String.format(Locale.ROOT, "CR-%d-%03d", year, id);
    }

    private void publishEvent(CreditEvent event) {
        eventPublisher.publishEvent(event);
    }

    private CreditEvent buildEvent(CreditRequest request, String eventType) {
        return new CreditEvent(
                UUID.randomUUID().toString(),
                eventType,
                request.getReference(),
                request.getId(),
                String.valueOf(request.getCustomerId()),
                request.getCustomerId(),
                request.getCustomerName(),
                request.getAmount(),
                request.getDurationMonths(),
                request.getCreditType() != null ? request.getCreditType().name() : null,
                request.getPurpose(),
                request.getSource() == CreditSource.TELEGRAM ? "TELEGRAM" : "ANGULAR",
                request.getStatus() != null ? request.getStatus().name() : null,
                request.getAdvisorName(),
                request.getAdvisorComment(),
                toIsoString(request.getDecidedAt()),
                toIsoString(request.getCreatedAt()),
                LocalDateTime.now().toString());
    }

    private String toIsoString(LocalDateTime value) {
        return value != null ? value.toString() : null;
    }
}
