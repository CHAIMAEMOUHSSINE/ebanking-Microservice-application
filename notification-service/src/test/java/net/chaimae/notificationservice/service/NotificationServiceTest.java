package net.chaimae.notificationservice.service;

import net.chaimae.notificationservice.dto.CreditEvent;
import net.chaimae.notificationservice.entities.Notification;
import net.chaimae.notificationservice.repository.NotificationRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock
    private NotificationRepository repository;

    @InjectMocks
    private NotificationService notificationService;

    @Test
    void approvedDecisionCreatesAcceptanceNotification() {
        when(repository.existsByEventId("evt-1")).thenReturn(false);
        when(repository.saveAndFlush(any(Notification.class))).thenAnswer(invocation -> invocation.getArgument(0));

        boolean stored = notificationService.handleCreditEvent(event("evt-1", "CreditRequestDecided", "APPROVED", "Dossier conforme"));

        assertThat(stored).isTrue();
        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(repository).saveAndFlush(captor.capture());
        Notification notification = captor.getValue();
        assertThat(notification.getEventId()).isEqualTo("evt-1");
        assertThat(notification.getCustomerId()).isEqualTo(1L);
        assertThat(notification.getReference()).isEqualTo("CR-2026-001");
        assertThat(notification.getDecision()).isEqualTo("APPROVED");
        assertThat(notification.getTitle()).isEqualTo("Demande CR-2026-001 acceptée");
        assertThat(notification.getMessage()).isEqualTo("Votre demande CR-2026-001 a été acceptée.");
        assertThat(notification.getReceivedAt()).isNotNull();
        assertThat(notification.getDecidedAt()).isNotNull();
    }

    @Test
    void rejectedDecisionIncludesMotifInNotification() {
        when(repository.existsByEventId("evt-2")).thenReturn(false);
        when(repository.saveAndFlush(any(Notification.class))).thenAnswer(invocation -> invocation.getArgument(0));

        boolean stored = notificationService.handleCreditEvent(event("evt-2", "CreditRequestDecided", "REJECTED", "Revenus insuffisants"));

        assertThat(stored).isTrue();
        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(repository).saveAndFlush(captor.capture());
        Notification notification = captor.getValue();
        assertThat(notification.getDecision()).isEqualTo("REJECTED");
        assertThat(notification.getTitle()).isEqualTo("Demande CR-2026-001 refusée");
        assertThat(notification.getMessage())
                .contains("refusée")
                .contains("Motif : Revenus insuffisants");
    }

    @Test
    void createdEventDoesNotCreateNotification() {
        boolean stored = notificationService.handleCreditEvent(event("evt-3", "CreditRequestCreated", "PENDING", null));

        assertThat(stored).isFalse();
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void duplicateEventIsIgnoredAndOnlyOneNotificationIsStored() {
        when(repository.existsByEventId("evt-1")).thenReturn(true);

        boolean stored = notificationService.handleCreditEvent(event("evt-1", "CreditRequestDecided", "APPROVED", null));

        assertThat(stored).isFalse();
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void uniqueConstraintViolationOnEventIdIsTreatedAsDuplicate() {
        when(repository.existsByEventId("evt-race")).thenReturn(false);
        when(repository.saveAndFlush(any(Notification.class)))
                .thenThrow(new DataIntegrityViolationException("uk_notification_event_id"));

        boolean stored = notificationService.handleCreditEvent(event("evt-race", "CreditRequestDecided", "APPROVED", null));

        assertThat(stored).isFalse();
    }

    @Test
    void resolvesClientFromClientIdWhenCustomerIdMissing() {
        when(repository.existsByEventId("evt-5")).thenReturn(false);
        when(repository.saveAndFlush(any(Notification.class))).thenAnswer(invocation -> invocation.getArgument(0));
        CreditEvent event = new CreditEvent("evt-5", "CreditRequestDecided", "CR-2026-009", 9L, "2",
                null, "Halima", new BigDecimal("10000"), 12, "PERSONAL", "Test", "TELEGRAM",
                "APPROVED", "Nadia", null, "2026-12-17T11:00:00", "2026-12-16T10:00:00", "2026-12-17T11:00:00");

        assertThat(notificationService.handleCreditEvent(event)).isTrue();
        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(repository).saveAndFlush(captor.capture());
        assertThat(captor.getValue().getCustomerId()).isEqualTo(2L);
    }

    @Test
    void eventWithoutEventIdOrClientIdentityIsIgnored() {
        assertThat(notificationService.handleCreditEvent(null)).isFalse();
        assertThat(notificationService.handleCreditEvent(event(" ", "CreditRequestDecided", "APPROVED", null))).isFalse();

        when(repository.existsByEventId("evt-6")).thenReturn(false);
        CreditEvent noClient = new CreditEvent("evt-6", "CreditRequestDecided", "CR-2026-001", 1L, null,
                null, null, null, null, null, null, null, "APPROVED", null, null, null, null, null);
        assertThat(notificationService.handleCreditEvent(noClient)).isFalse();
        verify(repository, never()).saveAndFlush(any());
    }

    private CreditEvent event(String eventId, String eventType, String status, String comment) {
        return new CreditEvent(eventId, eventType, "CR-2026-001", 1L, "1", 1L, "Chaimae",
                new BigDecimal("50000.00"), 36, "PERSONAL", "Achat ordinateur", "ANGULAR",
                status, "Nadia", comment, "2026-12-17T11:00:00", "2026-12-16T10:00:00", "2026-12-17T11:00:00");
    }
}
