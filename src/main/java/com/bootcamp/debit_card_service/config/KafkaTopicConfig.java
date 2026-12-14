package com.bootcamp.debit_card_service.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
public class KafkaTopicConfig {
    public static final String DEBIT_CARD_CREATED_TOPIC = "debit-card-created";
    public static final String ACCOUNT_MOVEMENT_REQUESTED_TOPIC = "account-movement-requested";
    public static final String ACCOUNT_CREATED_TOPIC = "account-created";
    public static final String ACCOUNT_BALANCE_UPDATED_TOPIC = "account-balance-updated";
    public static final String CREDIT_UPDATED_TOPIC = "credit-updated";
    public static final String ACCOUNT_MOVEMENT_RESULT_TOPIC = "account-movement-result";

    @Bean
    public NewTopic debitCardCreatedTopic() {
        return TopicBuilder.name(DEBIT_CARD_CREATED_TOPIC)
                .partitions(1)
                .replicas(1)
                .build();
    }

    @Bean
    public NewTopic accountMovementRequestedTopic() {
        return TopicBuilder.name(ACCOUNT_MOVEMENT_REQUESTED_TOPIC)
                .partitions(1)
                .replicas(1)
                .build();
    }
}
