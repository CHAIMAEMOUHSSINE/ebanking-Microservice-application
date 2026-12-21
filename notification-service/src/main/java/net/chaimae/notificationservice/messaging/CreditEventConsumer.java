package net.chaimae.notificationservice.messaging;

import net.chaimae.notificationservice.dto.CreditEvent;
import net.chaimae.notificationservice.service.NotificationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
public class CreditEventConsumer {

    private static final Logger log = LoggerFactory.getLogger(CreditEventConsumer.class);

    private final NotificationService notificationService;
    private final ObjectMapper objectMapper;

    public CreditEventConsumer(NotificationService notificationService, ObjectMapper objectMapper) {
        this.notificationService = notificationService;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(
            topics = "${ebank.kafka.topics.credit-decided:credit-request-decided}",
            groupId = "${spring.kafka.consumer.group-id:notification-service}")
    public void onCreditEvent(String payload) {
        CreditEvent event;
        try {
            event = objectMapper.readValue(payload, CreditEvent.class);
        } catch (Exception e) {
            log.error("Invalid credit event payload ignored: {}", payload, e);
            return;
        }
        notificationService.handleCreditEvent(event);
    }
}
