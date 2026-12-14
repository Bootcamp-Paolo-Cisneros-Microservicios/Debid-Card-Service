package com.bootcamp.debit_card_service.event.listener;

import com.bootcamp.debit_card_service.config.KafkaTopicConfig;
import com.bootcamp.debit_card_service.event.dto.AccountMovementRequestedEvent;
import com.bootcamp.debit_card_service.event.dto.AccountMovementResultEvent;
import com.bootcamp.debit_card_service.service.interfaces.DebitCardPaymentService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class AccountMovementResultListener {

    private final DebitCardPaymentService debitCardPaymentService;

    @KafkaListener(topics = KafkaTopicConfig.ACCOUNT_MOVEMENT_RESULT_TOPIC)
    public void onMovementResult(AccountMovementResultEvent event) {
        if (!AccountMovementRequestedEvent.ORIGIN_DEBIT_CARD.equals(event.origin())) {
            log.debug("Ignoring movement result {} from origin {}", event.requestId(), event.origin());
            return;
        }
        log.info("Received AccountMovementResultEvent {} (success={})", event.requestId(), event.success());
        debitCardPaymentService.applyMovementResult(event).blockingAwait();
    }
}
