package net.chaimae.notificationservice.service;

import net.chaimae.notificationservice.dto.CreditEvent;
import net.chaimae.notificationservice.entities.Notification;
import net.chaimae.notificationservice.repository.NotificationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.List;

@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);
    private static final String DECIDED_EVENT = "CreditRequestDecided";

    private final NotificationRepository notificationRepository;

    public NotificationService(NotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
    }

    /**
     * Handles a credit event from Kafka. Only CreditRequestDecided events create a client notification.
     * Idempotent: if the same eventId was already processed (or stored), no second notification is created.
     *
     * @return true if a new notification was stored, false if the event was ignored or was a duplicate.
     */
    public boolean handleCreditEvent(CreditEvent event) {
        if (event == null || event.eventId() == null || event.eventId().isBlank()) {
            log.warn("Ignoring credit event without eventId");
            return false;
        }
        if (!DECIDED_EVENT.equals(event.eventType())) {
            log.debug("Ignoring event {} of type {}", event.eventId(), event.eventType());
            return false;
        }
        if (notificationRepository.existsByEventId(event.eventId())) {
            log.info("Duplicate event {} ignored (already processed)", event.eventId());
            return false;
        }

        Long customerId = resolveCustomerId(event);
        if (customerId == null) {
            log.warn("Ignoring decision event {} without client identity", event.eventId());
            return false;
        }

        boolean approved = "APPROVED".equalsIgnoreCase(event.status());
        String reference = (event.reference() != null && !event.reference().isBlank())
                ? event.reference()
                : "demande #" + event.creditRequestId();
        String advisorComment = (event.advisorComment() != null && !event.advisorComment().isBlank())
                ? event.advisorComment().trim()
                : null;

        String title;
        String message;
        if (approved) {
            title = "Demande " + reference + " acceptée";
            message = "Votre demande " + reference + " a été acceptée.";
        } else {
            title = "Demande " + reference + " refusée";
            message = "Votre demande " + reference + " a été refusée."
                    + (advisorComment != null ? " Motif : " + advisorComment : "");
        }

        Notification notification = Notification.builder()
                .eventId(event.eventId())
                .eventType(event.eventType())
                .reference(event.reference())
                .customerId(customerId)
                .clientId(event.clientId())
                .customerName(event.customerName())
                .title(title)
                .message(message)
                .decision(approved ? "APPROVED" : "REJECTED")
                .advisorName(event.advisorName())
                .advisorComment(advisorComment)
                .channel(event.channel())
                .amount(event.amount())
                .eventCreatedAt(parseDateTime(event.createdAt()))
                .decidedAt(parseDateTime(event.decidedAt()))
                .receivedAt(LocalDateTime.now())
                .build();

        try {
            notificationRepository.saveAndFlush(notification);
            log.info("Notification stored for event {} (reference {}, client {})", event.eventId(), reference, customerId);
            return true;
        } catch (DataIntegrityViolationException e) {
            // Unique constraint on event_id: a concurrent/duplicate delivery already inserted it.
            log.info("Duplicate event {} ignored (unique constraint)", event.eventId());
            return false;
        }
    }

    public List<Notification> getNotificationsForCustomer(Long customerId) {
        return notificationRepository.findByCustomerIdOrderByReceivedAtDescIdDesc(customerId);
    }

    private Long resolveCustomerId(CreditEvent event) {
        if (event.customerId() != null) {
            return event.customerId();
        }
        if (event.clientId() != null && !event.clientId().isBlank()) {
            try {
                return Long.parseLong(event.clientId().trim());
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }

    private LocalDateTime parseDateTime(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalDateTime.parse(value.trim());
        } catch (DateTimeParseException e) {
            return null;
        }
    }
}
