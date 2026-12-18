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
import net.chaimae.creditservice.exceptions.CustomerNotFoundException;
import net.chaimae.creditservice.exceptions.ResourceNotFoundException;
import net.chaimae.creditservice.repository.CreditRequestRepository;
import net.chaimae.creditservice.repository.TelegramLinkRepository;
import net.chaimae.creditservice.security.AuthenticatedUser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CreditServiceTest {

    @Mock
    private CreditRequestRepository repository;

    @Mock
    private CustomerClient customerClient;

    @Mock
    private TelegramLinkRepository telegramLinkRepository;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private CreditService creditService;

    private static final AuthenticatedUser CLIENT_1 = new AuthenticatedUser(1L, "sub-1", "client1", "chaimae@gmail.com", Set.of("ROLE_CLIENT"));
    private static final AuthenticatedUser CLIENT_2 = new AuthenticatedUser(2L, "sub-2", "client2", "halima@gmail.com", Set.of("ROLE_CLIENT"));
    private static final AuthenticatedUser ADVISOR = new AuthenticatedUser(null, "sub-9", "conseiller1", "conseiller@ebank.ma", Set.of("ROLE_CONSEILLER"));

    @Test
    void createCreditForcesPendingStatusAssignsReferenceAndPublishesCreatedEvent() {
        when(customerClient.getCustomer(1L)).thenReturn(new CustomerDto(1L, "Chaimae", "chaimae@gmail.com"));
        when(repository.save(any(CreditRequest.class))).thenAnswer(invocation -> {
            CreditRequest entity = invocation.getArgument(0);
            if (entity.getId() == null) {
                entity.setId(10L);
            }
            return entity;
        });

        CreditRequest created = creditService.createCredit(new CreditRequestCreate(
                1L, null, new BigDecimal("50000"), 36, null, CreditSource.WEB));

        ArgumentCaptor<CreditRequest> savedCaptor = ArgumentCaptor.forClass(CreditRequest.class);
        verify(repository, org.mockito.Mockito.times(2)).save(savedCaptor.capture());
        CreditRequest saved = savedCaptor.getValue();

        assertThat(created.getId()).isEqualTo(10L);
        assertThat(created.getReference()).isEqualTo("CR-" + LocalDateTime.now().getYear() + "-010");
        assertThat(created.getStatus()).isEqualTo(CreditStatus.PENDING);
        assertThat(created.getSource()).isEqualTo(CreditSource.WEB);
        assertThat(created.getCreditType()).isEqualTo(CreditType.PERSONAL);
        assertThat(created.getPurpose()).isEqualTo("Demande de crédit");
        assertThat(created.getAmount()).isEqualByComparingTo("50000.00");
        assertThat(created.getCustomerName()).isEqualTo("Chaimae");

        ArgumentCaptor<Object> eventCaptor = ArgumentCaptor.forClass(Object.class);
        verify(eventPublisher).publishEvent(eventCaptor.capture());
        CreditEvent event = (CreditEvent) eventCaptor.getValue();
        assertThat(event.eventId()).isNotBlank();
        assertThat(event.eventType()).isEqualTo("CreditRequestCreated");
        assertThat(event.reference()).isEqualTo(created.getReference());
        assertThat(event.clientId()).isEqualTo("1");
        assertThat(event.customerId()).isEqualTo(1L);
        assertThat(event.amount()).isEqualByComparingTo("50000.00");
        assertThat(event.channel()).isEqualTo("ANGULAR");
        assertThat(event.status()).isEqualTo("PENDING");
        assertThat(event.durationMonths()).isEqualTo(36);
    }

    @Test
    void createCreditUsesTelegramChannelAndTrimsPurpose() {
        when(customerClient.getCustomer(2L)).thenReturn(new CustomerDto(2L, "Halima", "halima@gmail.com"));
        when(repository.save(any(CreditRequest.class))).thenAnswer(invocation -> {
            CreditRequest entity = invocation.getArgument(0);
            if (entity.getId() == null) {
                entity.setId(11L);
            }
            return entity;
        });

        CreditRequest created = creditService.createCredit(new CreditRequestCreate(
                2L, CreditType.AUTO, new BigDecimal("90000.50"), 48, "  Voiture  ", CreditSource.TELEGRAM));

        assertThat(created.getSource()).isEqualTo(CreditSource.TELEGRAM);
        assertThat(created.getCreditType()).isEqualTo(CreditType.AUTO);
        assertThat(created.getPurpose()).isEqualTo("Voiture");

        ArgumentCaptor<Object> eventCaptor = ArgumentCaptor.forClass(Object.class);
        verify(eventPublisher).publishEvent(eventCaptor.capture());
        CreditEvent event = (CreditEvent) eventCaptor.getValue();
        assertThat(event.channel()).isEqualTo("TELEGRAM");
        assertThat(event.reference()).endsWith("-011");
    }

    @Test
    void createCreditRejectsUnknownCustomer() {
        when(customerClient.getCustomer(99L)).thenThrow(new CustomerNotFoundException(99L));

        assertThatThrownBy(() -> creditService.createCredit(new CreditRequestCreate(
                99L, CreditType.PERSONAL, new BigDecimal("1000"), 12, "Test", null)))
                .isInstanceOf(CustomerNotFoundException.class);

        verify(repository, never()).save(any());
        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    void createCreditForClientAlwaysUsesIdentityFromJwt() {
        when(customerClient.getCustomer(1L)).thenReturn(new CustomerDto(1L, "Chaimae", "chaimae@gmail.com"));
        when(repository.save(any(CreditRequest.class))).thenAnswer(invocation -> {
            CreditRequest entity = invocation.getArgument(0);
            if (entity.getId() == null) {
                entity.setId(12L);
            }
            return entity;
        });

        CreditRequest created = creditService.createCreditForClient(CLIENT_1,
                new ClientCreditRequestCreate(new BigDecimal("20000"), 12, null, null));

        assertThat(created.getCustomerId()).isEqualTo(1L);
        assertThat(created.getSource()).isEqualTo(CreditSource.WEB);
        assertThat(created.getCreditType()).isEqualTo(CreditType.PERSONAL);
        assertThat(created.getPurpose()).isEqualTo("Demande de crédit");
    }

    @Test
    void createCreditForTelegramRequiresAssociation() {
        when(telegramLinkRepository.findByTelegramUserId(777L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> creditService.createCreditForTelegram(777L,
                new TelegramCreditRequestCreate(777L, new BigDecimal("30000"), 24, null, null)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("pas associé");

        verify(repository, never()).save(any());
    }

    @Test
    void createCreditForTelegramResolvesClientFromAssociation() {
        when(telegramLinkRepository.findByTelegramUserId(777L)).thenReturn(Optional.of(TelegramLink.builder()
                .customerId(1L).customerName("Chaimae").telegramUserId(777L).linkedAt(LocalDateTime.now()).build()));
        when(customerClient.getCustomer(1L)).thenReturn(new CustomerDto(1L, "Chaimae", "chaimae@gmail.com"));
        when(repository.save(any(CreditRequest.class))).thenAnswer(invocation -> {
            CreditRequest entity = invocation.getArgument(0);
            if (entity.getId() == null) {
                entity.setId(13L);
            }
            return entity;
        });

        CreditRequest created = creditService.createCreditForTelegram(777L,
                new TelegramCreditRequestCreate(777L, new BigDecimal("50000"), 36, null, null));

        assertThat(created.getCustomerId()).isEqualTo(1L);
        assertThat(created.getSource()).isEqualTo(CreditSource.TELEGRAM);
        ArgumentCaptor<Object> eventCaptor = ArgumentCaptor.forClass(Object.class);
        verify(eventPublisher).publishEvent(eventCaptor.capture());
        assertThat(((CreditEvent) eventCaptor.getValue()).channel()).isEqualTo("TELEGRAM");
    }

    @Test
    void approveCreditMovesPendingRequestToApprovedAndPublishesDecidedEvent() {
        CreditRequest pending = pendingRequest();
        when(repository.findById(5L)).thenReturn(Optional.of(pending));
        when(repository.save(any(CreditRequest.class))).thenAnswer(invocation -> invocation.getArgument(0));

        CreditRequest approved = creditService.approveCredit(5L, new CreditDecisionRequest("  Nadia  ", "Dossier conforme"));

        assertThat(approved.getStatus()).isEqualTo(CreditStatus.APPROVED);
        assertThat(approved.getAdvisorName()).isEqualTo("Nadia");
        assertThat(approved.getAdvisorComment()).isEqualTo("Dossier conforme");
        assertThat(approved.getDecidedAt()).isNotNull();

        ArgumentCaptor<Object> eventCaptor = ArgumentCaptor.forClass(Object.class);
        verify(eventPublisher).publishEvent(eventCaptor.capture());
        CreditEvent event = (CreditEvent) eventCaptor.getValue();
        assertThat(event.eventType()).isEqualTo("CreditRequestDecided");
        assertThat(event.reference()).isEqualTo("CR-2026-005");
        assertThat(event.status()).isEqualTo("APPROVED");
        assertThat(event.advisorName()).isEqualTo("Nadia");
        assertThat(event.advisorComment()).isEqualTo("Dossier conforme");
        assertThat(event.channel()).isEqualTo("ANGULAR");
    }

    @Test
    void approveCreditUsesDefaultAdvisorWhenMissing() {
        CreditRequest pending = pendingRequest();
        when(repository.findById(5L)).thenReturn(Optional.of(pending));
        when(repository.save(any(CreditRequest.class))).thenAnswer(invocation -> invocation.getArgument(0));

        CreditRequest approved = creditService.approveCredit(5L, null);

        assertThat(approved.getAdvisorName()).isEqualTo("Conseiller");
        assertThat(approved.getStatus()).isEqualTo(CreditStatus.APPROVED);
    }

    @Test
    void rejectCreditRequiresReason() {
        CreditRequest pending = pendingRequest();
        when(repository.findById(5L)).thenReturn(Optional.of(pending));

        assertThatThrownBy(() -> creditService.rejectCredit(5L, new CreditDecisionRequest("Nadia", "   ")))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("motif de refus")
                .satisfies(ex -> assertThat(((BusinessRuleException) ex).getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));

        verify(repository, never()).save(any());
        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    void rejectCreditMovesPendingRequestToRejectedAndPublishesDecidedEvent() {
        CreditRequest pending = pendingRequest();
        when(repository.findById(5L)).thenReturn(Optional.of(pending));
        when(repository.save(any(CreditRequest.class))).thenAnswer(invocation -> invocation.getArgument(0));

        CreditRequest rejected = creditService.rejectCredit(5L, new CreditDecisionRequest("Nadia", "Revenus insuffisants"));

        assertThat(rejected.getStatus()).isEqualTo(CreditStatus.REJECTED);
        assertThat(rejected.getAdvisorComment()).isEqualTo("Revenus insuffisants");
        ArgumentCaptor<Object> eventCaptor = ArgumentCaptor.forClass(Object.class);
        verify(eventPublisher).publishEvent(eventCaptor.capture());
        assertThat(((CreditEvent) eventCaptor.getValue()).status()).isEqualTo("REJECTED");
    }

    @Test
    void cannotProcessAlreadyDecidedRequest() {
        CreditRequest approved = pendingRequest();
        approved.setStatus(CreditStatus.APPROVED);
        when(repository.findById(5L)).thenReturn(Optional.of(approved));

        assertThatThrownBy(() -> creditService.approveCredit(5L, new CreditDecisionRequest("Nadia", null)))
                .isInstanceOf(BusinessRuleException.class)
                .satisfies(ex -> assertThat(((BusinessRuleException) ex).getStatus()).isEqualTo(HttpStatus.CONFLICT));
        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    void updateCreditOnlyAllowedWhilePending() {
        CreditRequest rejected = pendingRequest();
        rejected.setStatus(CreditStatus.REJECTED);
        when(repository.findById(5L)).thenReturn(Optional.of(rejected));

        CreditRequestUpdate update = new CreditRequestUpdate(
                CreditType.BUSINESS, new BigDecimal("7000"), 12, "Nouvel objet");

        assertThatThrownBy(() -> creditService.updateCredit(5L, update))
                .isInstanceOf(BusinessRuleException.class);
        verify(repository, never()).save(any());
    }

    @Test
    void updateCreditChangesFieldsWhenPending() {
        CreditRequest pending = pendingRequest();
        when(repository.findById(5L)).thenReturn(Optional.of(pending));
        when(repository.save(any(CreditRequest.class))).thenAnswer(invocation -> invocation.getArgument(0));

        CreditRequest updated = creditService.updateCredit(5L, new CreditRequestUpdate(
                CreditType.BUSINESS, new BigDecimal("7500.5"), 18, "  Nouvel objet  "));

        assertThat(updated.getCreditType()).isEqualTo(CreditType.BUSINESS);
        assertThat(updated.getAmount()).isEqualByComparingTo("7500.50");
        assertThat(updated.getDurationMonths()).isEqualTo(18);
        assertThat(updated.getPurpose()).isEqualTo("Nouvel objet");
        assertThat(updated.getStatus()).isEqualTo(CreditStatus.PENDING);
    }

    @Test
    void clientCanViewOwnRequestButNotAnotherClientsRequest() {
        CreditRequest own = pendingRequest();
        when(repository.findById(5L)).thenReturn(Optional.of(own));

        assertThat(creditService.getCreditById(5L, CLIENT_1).getId()).isEqualTo(5L);
        assertThat(creditService.getCreditById(5L, ADVISOR).getId()).isEqualTo(5L);
        assertThatThrownBy(() -> creditService.getCreditById(5L, CLIENT_2))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void clientCannotFetchAnotherClientsRequestByReference() {
        CreditRequest request = pendingRequest();
        request.setReference("CR-2026-005");
        when(repository.findByReference("CR-2026-005")).thenReturn(Optional.of(request));

        assertThat(creditService.getCreditByReference("CR-2026-005", CLIENT_1).getReference()).isEqualTo("CR-2026-005");
        assertThatThrownBy(() -> creditService.getCreditByReference("CR-2026-005", CLIENT_2))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void clientCannotListAnotherClientsRequests() {
        assertThatThrownBy(() -> creditService.getCreditsByCustomer(2L, CLIENT_1))
                .isInstanceOf(AccessDeniedException.class);
        when(repository.findByCustomerIdOrderByCreatedAtDescIdDesc(1L)).thenReturn(List.of(pendingRequest()));
        assertThat(creditService.getCreditsByCustomer(1L, CLIENT_1)).hasSize(1);
        assertThat(creditService.getCreditsByCustomer(2L, ADVISOR)).isEmpty();
    }

    @Test
    void clientCannotUpdateAnotherClientsRequest() {
        when(repository.findById(5L)).thenReturn(Optional.of(pendingRequest()));
        CreditRequestUpdate update = new CreditRequestUpdate(CreditType.PERSONAL, new BigDecimal("20000"), 12, "Test");

        assertThatThrownBy(() -> creditService.updateCredit(5L, update, CLIENT_2))
                .isInstanceOf(AccessDeniedException.class);
        verify(repository, never()).save(any());
    }

    @Test
    void statisticsComputesCountsAndAverageDecisionDaysExcludingPending() {
        LocalDateTime now = LocalDateTime.of(2026, 12, 17, 12, 0);

        CreditRequest pending = CreditRequest.builder().id(1L).status(CreditStatus.PENDING)
                .createdAt(now.minusDays(1)).build();
        CreditRequest approved = CreditRequest.builder().id(2L).status(CreditStatus.APPROVED)
                .createdAt(now.minusDays(5)).decidedAt(now.minusDays(3)).build(); // 2 days
        CreditRequest rejected = CreditRequest.builder().id(3L).status(CreditStatus.REJECTED)
                .createdAt(now.minusDays(10)).decidedAt(now.minusDays(6)).build(); // 4 days
        CreditRequest old = CreditRequest.builder().id(4L).status(CreditStatus.APPROVED)
                .createdAt(now.minusDays(40)).decidedAt(now.minusDays(39)).build();

        when(repository.findAllByOrderByCreatedAtDescIdDesc()).thenReturn(List.of(pending, approved, rejected, old));

        CreditStatisticsResponse stats = creditService.getStatistics(null, null);

        assertThat(stats.total()).isEqualTo(4);
        assertThat(stats.pending()).isEqualTo(1);
        assertThat(stats.approved()).isEqualTo(2);
        assertThat(stats.rejected()).isEqualTo(1);
        assertThat(stats.decidedCount()).isEqualTo(3);
        assertThat(stats.averageDecisionDays()).isEqualTo(2.33); // (2 + 4 + 1) / 3

        // Period filter on deposit date (createdAt): only requests deposited in the last 7 days.
        // Pending (1 day ago) and approved (5 days ago) are in range; rejected (10 days ago) is excluded.
        CreditStatisticsResponse filtered = creditService.getStatistics(now.toLocalDate().minusDays(6), now.toLocalDate());
        assertThat(filtered.total()).isEqualTo(2);
        assertThat(filtered.pending()).isEqualTo(1);
        assertThat(filtered.approved()).isEqualTo(1);
        assertThat(filtered.decidedCount()).isEqualTo(1);
        assertThat(filtered.averageDecisionDays()).isEqualTo(2.0);
    }

    @Test
    void getMissingCreditThrowsNotFound() {
        when(repository.findById(404L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> creditService.getCreditById(404L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void deleteMissingCreditThrowsNotFound() {
        when(repository.findById(404L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> creditService.deleteCredit(404L))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(repository, never()).delete(any());
    }

    private CreditRequest pendingRequest() {
        return CreditRequest.builder()
                .id(5L)
                .reference("CR-2026-005")
                .customerId(1L)
                .customerName("Chaimae")
                .creditType(CreditType.PERSONAL)
                .amount(new BigDecimal("20000.00"))
                .durationMonths(12)
                .purpose("Test")
                .status(CreditStatus.PENDING)
                .source(CreditSource.WEB)
                .createdAt(LocalDateTime.of(2026, 12, 17, 10, 0))
                .updatedAt(LocalDateTime.of(2026, 12, 17, 10, 0))
                .build();
    }
}
