package net.chaimae.creditservice.messaging;

import net.chaimae.creditservice.dto.CreditEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CreditEventPublisherTest {

    @Mock
    private KafkaTemplate<String, String> kafkaTemplate;

    private CreditEventPublisher publisher;

    @BeforeEach
    void setUp() {
        publisher = new CreditEventPublisher(kafkaTemplate, new ObjectMapper(),
                "credit-request-created", "credit-request-decided");
    }

    @Test
    void publishesCreatedEventToCreatedTopicWithReferenceAsKeyAndJsonPayload() {
        when(kafkaTemplate.send(anyString(), anyString(), anyString()))
                .thenReturn(CompletableFuture.completedFuture(null));

        publisher.onCreditEvent(event("CreditRequestCreated", "CR-2026-001"));

        ArgumentCaptor<String> topic = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> key = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> payload = ArgumentCaptor.forClass(String.class);
        verify(kafkaTemplate).send(topic.capture(), key.capture(), payload.capture());

        assertThat(topic.getValue()).isEqualTo("credit-request-created");
        assertThat(key.getValue()).isEqualTo("CR-2026-001");
        assertThat(payload.getValue())
                .contains("\"eventId\":\"evt-001\"")
                .contains("\"eventType\":\"CreditRequestCreated\"")
                .contains("\"reference\":\"CR-2026-001\"")
                .contains("\"clientId\":\"1\"")
                .contains("\"amount\":50000")
                .contains("\"channel\":\"TELEGRAM\"");
    }

    @Test
    void publishesDecidedEventToDecidedTopic() {
        when(kafkaTemplate.send(anyString(), anyString(), anyString()))
                .thenReturn(CompletableFuture.completedFuture(null));

        publisher.onCreditEvent(event("CreditRequestDecided", "CR-2026-002"));

        ArgumentCaptor<String> topic = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> key = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> payload = ArgumentCaptor.forClass(String.class);
        verify(kafkaTemplate).send(topic.capture(), key.capture(), payload.capture());

        assertThat(topic.getValue()).isEqualTo("credit-request-decided");
        assertThat(key.getValue()).isEqualTo("CR-2026-002");
        assertThat(payload.getValue()).contains("\"eventType\":\"CreditRequestDecided\"");
    }

    private CreditEvent event(String type, String reference) {
        return new CreditEvent("evt-001", type, reference, 1L, "1", 1L, "Chaimae",
                new BigDecimal("50000.00"), 36, "PERSONAL", "Achat ordinateur", "TELEGRAM",
                "PENDING", null, null, null, "2026-12-17T10:00:00", "2026-12-17T10:00:00");
    }
}
