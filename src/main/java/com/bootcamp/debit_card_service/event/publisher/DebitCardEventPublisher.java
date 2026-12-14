package com.bootcamp.debit_card_service.event.publisher;

import com.bootcamp.debit_card_service.config.KafkaTopicConfig;
import com.bootcamp.debit_card_service.event.dto.AccountMovementRequestedEvent;
import com.bootcamp.debit_card_service.event.dto.DebitCardCreatedEvent;
import com.bootcamp.debit_card_service.model.document.DebitCard;
import com.bootcamp.debit_card_service.model.document.DebitCardMovement;
import io.reactivex.rxjava3.core.Completable;
import io.reactivex.rxjava3.core.Single;
import io.reactivex.rxjava3.schedulers.Schedulers;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class DebitCardEventPublisher {

    private final KafkaTemplate<String, Object> kafkaTemplate;

    public Completable publishDebitCardCreated(DebitCard debitCard) {
        DebitCardCreatedEvent event = new DebitCardCreatedEvent(
                debitCard.getId(), debitCard.getCardNumber(), debitCard.getCustomerId(), debitCard.getMainAccountId()
        );
        return send(KafkaTopicConfig.DEBIT_CARD_CREATED_TOPIC, debitCard.getId(), event)
                .onErrorComplete();
    }

    public Completable publishMovementRequested(DebitCardMovement movement, List<String> accountIds) {
        AccountMovementRequestedEvent event = new AccountMovementRequestedEvent(
                movement.getId(), AccountMovementRequestedEvent.ORIGIN_DEBIT_CARD, AccountMovementRequestedEvent.DEBIT,
                accountIds, movement.getAmount()
        );
        return send(KafkaTopicConfig.ACCOUNT_MOVEMENT_REQUESTED_TOPIC, movement.getId(), event);
    }

    private Completable send(String topic, String key, Object event) {
        String eventName = event.getClass().getSimpleName();
        return Single.defer(() -> Single.fromCompletionStage(kafkaTemplate.send(topic, key, event)))
                .observeOn(Schedulers.io())
                .doOnSuccess(result -> log.info("Published {} to {} with key {}", eventName, topic, key))
                .doOnError(error -> log.error("Could not publish {} to {} with key {}", eventName, topic, key, error))
                .ignoreElement();
    }
}
