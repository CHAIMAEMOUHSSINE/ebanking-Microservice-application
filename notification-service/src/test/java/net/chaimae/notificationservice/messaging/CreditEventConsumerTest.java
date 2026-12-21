package net.chaimae.notificationservice.messaging;

import net.chaimae.notificationservice.dto.CreditEvent;
import net.chaimae.notificationservice.service.NotificationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class CreditEventConsumerTest {

    @Mock
    private NotificationService notificationService;

    private CreditEventConsumer consumer;

    @BeforeEach
    void setUp() {
        consumer = new CreditEventConsumer(notificationService, new ObjectMapper());
    }

    @Test
    void parsesJsonPayloadAndDelegatesToService() {
        String payload = """
                {"eventId":"evt-001","eventType":"CreditRequestDecided","reference":"CR-2026-001",
                 "creditRequestId":1,"clientId":"1","customerId":1,"customerName":"Chaimae",
                 "amount":50000.00,"durationMonths":36,"creditType":"PERSONAL","purpose":"Achat",
                 "channel":"ANGULAR","status":"APPROVED","advisorName":"Nadia","advisorComment":"OK",
                 "decidedAt":"2026-12-17T11:00:00","createdAt":"2026-12-16T10:00:00",
                 "occurredAt":"2026-12-17T11:00:00"}
                """;

        consumer.onCreditEvent(payload);

        ArgumentCaptor<CreditEvent> captor = ArgumentCaptor.forClass(CreditEvent.class);
        verify(notificationService).handleCreditEvent(captor.capture());
        CreditEvent event = captor.getValue();
        assertThat(event.eventId()).isEqualTo("evt-001");
        assertThat(event.eventType()).isEqualTo("CreditRequestDecided");
        assertThat(event.reference()).isEqualTo("CR-2026-001");
        assertThat(event.customerId()).isEqualTo(1L);
        assertThat(event.status()).isEqualTo("APPROVED");
        assertThat(event.advisorComment()).isEqualTo("OK");
    }

    @Test
    void invalidJsonIsIgnoredWithoutThrowing() {
        assertThatCode(() -> consumer.onCreditEvent("not-json")).doesNotThrowAnyException();
        verifyNoInteractions(notificationService);
    }

    @Test
    void delegatesEvenForCreatedEventsSoServiceCanFilter() {
        consumer.onCreditEvent("{\"eventId\":\"e1\",\"eventType\":\"CreditRequestCreated\",\"reference\":\"CR-2026-001\"}");
        verify(notificationService).handleCreditEvent(any(CreditEvent.class));
    }
}
