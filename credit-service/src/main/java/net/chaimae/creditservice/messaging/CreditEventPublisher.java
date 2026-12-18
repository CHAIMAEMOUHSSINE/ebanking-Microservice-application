package net.chaimae.creditservice.messaging;

import net.chaimae.creditservice.dto.CreditEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import tools.jackson.databind.ObjectMapper;

@Component
public class CreditEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(CreditEventPublisher.class);

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;
    private final String createdTopic;
    private final String decidedTopic;

    public CreditEventPublisher(
            KafkaTemplate<String, String> kafkaTemplate,
            ObjectMapper objectMapper,
            @Value("${ebank.kafka.topics.credit-created:credit-request-created}") String createdTopic,
            @Value("${ebank.kafka.topics.credit-decided:credit-request-decided}") String decidedTopic) {
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
        this.createdTopic = createdTopic;
        this.decidedTopic = decidedTopic;
    }

    /**
     * Only invoked after the surrounding database transaction has committed, so an event is
     * never published for a credit request that was not actually persisted.
     * The Kafka message key is the credit request reference (e.g. CR-2026-001).
     */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onCreditEvent(CreditEvent event) {
        String topic = "CreditRequestCreated".equals(event.eventType()) ? createdTopic : decidedTopic;
        try {
            String payload = objectMapper.writeValueAsString(event);
            var future = kafkaTemplate.send(topic, event.reference(), payload);
            if (future != null) {
                future.whenComplete((result, ex) -> {
                    if (ex != null) {
                        log.error("Failed to publish {} for reference {}", event.eventType(), event.reference(), ex);
                    } else {
                        log.info("Published {} for reference {} to topic {} (key={})",
                                event.eventType(), event.reference(), topic, event.reference());
                    }
                });
            }
        } catch (Exception e) {
            log.error("Could not publish {} event for reference {}", event.eventType(), event.reference(), e);
        }
    }
}
