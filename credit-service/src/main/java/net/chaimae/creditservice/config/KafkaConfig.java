package net.chaimae.creditservice.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
public class KafkaConfig {

    @Bean
    @ConditionalOnProperty(name = "ebank.kafka.auto-create-topics", havingValue = "true", matchIfMissing = true)
    NewTopic creditRequestCreatedTopic(@Value("${ebank.kafka.topics.credit-created:credit-request-created}") String topicName) {
        return TopicBuilder.name(topicName).partitions(1).replicas(1).build();
    }

    @Bean
    @ConditionalOnProperty(name = "ebank.kafka.auto-create-topics", havingValue = "true", matchIfMissing = true)
    NewTopic creditRequestDecidedTopic(@Value("${ebank.kafka.topics.credit-decided:credit-request-decided}") String topicName) {
        return TopicBuilder.name(topicName).partitions(1).replicas(1).build();
    }
}
