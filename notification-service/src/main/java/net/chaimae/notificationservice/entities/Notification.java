package net.chaimae.notificationservice.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "notifications",
        uniqueConstraints = @UniqueConstraint(name = "uk_notification_event_id", columnNames = "event_id"))
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * Unique identifier of the Kafka event. The UNIQUE constraint guarantees
     * idempotent consumption even if Kafka delivers the same event twice.
     */
    @Column(name = "event_id", nullable = false, unique = true, length = 64)
    private String eventId;

    @Column(nullable = false)
    private String eventType;

    @Column(length = 40)
    private String reference;

    @Column(nullable = false)
    private Long customerId;

    private String clientId;

    private String customerName;

    @Column(nullable = false, length = 255)
    private String title;

    @Column(nullable = false, length = 1000)
    private String message;

    @Column(nullable = false, length = 20)
    private String decision;

    private String advisorName;

    @Column(length = 500)
    private String advisorComment;

    @Column(length = 20)
    private String channel;

    private BigDecimal amount;

    private LocalDateTime eventCreatedAt;

    private LocalDateTime decidedAt;

    @Column(nullable = false)
    private LocalDateTime receivedAt;

    private LocalDateTime readAt;
}
