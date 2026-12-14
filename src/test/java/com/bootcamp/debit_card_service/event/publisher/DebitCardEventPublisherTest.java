package com.bootcamp.debit_card_service.event.publisher;

import com.bootcamp.debit_card_service.config.KafkaTopicConfig;
import com.bootcamp.debit_card_service.event.dto.AccountMovementRequestedEvent;
import com.bootcamp.debit_card_service.event.dto.DebitCardCreatedEvent;
import com.bootcamp.debit_card_service.model.document.DebitCard;
import com.bootcamp.debit_card_service.model.document.DebitCardMovement;
import com.bootcamp.debit_card_service.model.enums.MovementStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DebitCardEventPublisherTest {

    private static final String CARD_ID = "card-1";
    private static final String CARD_NUMBER = "4000123456789010";
    private static final String MOVEMENT_ID = "movement-1";
    private static final List<String> ACCOUNT_IDS = List.of("account-1", "account-2");
    private static final BigDecimal AMOUNT = new BigDecimal("80.00");

    @Mock
    private KafkaTemplate<String, Object> kafkaTemplate;

    @InjectMocks
    private DebitCardEventPublisher debitCardEventPublisher;

    @Captor
    private ArgumentCaptor<Object> eventCaptor;

    @Test
    void publishDebitCardCreated_whenEventIsSent_completes() {
        when(kafkaTemplate.send(eq(KafkaTopicConfig.DEBIT_CARD_CREATED_TOPIC), eq(CARD_ID), any()))
                .thenReturn(sent());

        debitCardEventPublisher.publishDebitCardCreated(debitCard())
                .test()
                .awaitDone(5, TimeUnit.SECONDS)
                .assertComplete()
                .assertNoErrors();

        verify(kafkaTemplate).send(eq(KafkaTopicConfig.DEBIT_CARD_CREATED_TOPIC), eq(CARD_ID), eventCaptor.capture());
        assertThat(eventCaptor.getValue())
                .isEqualTo(new DebitCardCreatedEvent(CARD_ID, CARD_NUMBER, "customer-1", "account-1"));
    }

    @Test
    void publishDebitCardCreated_whenSendFails_completesAnyway() {
        when(kafkaTemplate.send(eq(KafkaTopicConfig.DEBIT_CARD_CREATED_TOPIC), eq(CARD_ID), any()))
                .thenReturn(failed(new IllegalStateException("Kafka unavailable")));

        debitCardEventPublisher.publishDebitCardCreated(debitCard())
                .test()
                .awaitDone(5, TimeUnit.SECONDS)
                .assertComplete()
                .assertNoErrors();
    }

    @Test
    void publishMovementRequested_whenCommandIsSent_completes() {
        when(kafkaTemplate.send(eq(KafkaTopicConfig.ACCOUNT_MOVEMENT_REQUESTED_TOPIC), eq(MOVEMENT_ID), any()))
                .thenReturn(sent());

        debitCardEventPublisher.publishMovementRequested(movement(), ACCOUNT_IDS)
                .test()
                .awaitDone(5, TimeUnit.SECONDS)
                .assertComplete()
                .assertNoErrors();

        verify(kafkaTemplate).send(
                eq(KafkaTopicConfig.ACCOUNT_MOVEMENT_REQUESTED_TOPIC), eq(MOVEMENT_ID), eventCaptor.capture());
        assertThat(eventCaptor.getValue()).isInstanceOfSatisfying(AccountMovementRequestedEvent.class, command -> {
            assertThat(command.requestId()).isEqualTo(MOVEMENT_ID);
            assertThat(command.origin()).isEqualTo(AccountMovementRequestedEvent.ORIGIN_DEBIT_CARD);
            assertThat(command.type()).isEqualTo(AccountMovementRequestedEvent.DEBIT);
            assertThat(command.accountIds()).containsExactlyElementsOf(ACCOUNT_IDS);
            assertThat(command.amount()).isEqualByComparingTo(AMOUNT);
        });
    }

    @Test
    void publishMovementRequested_whenSendFails_propagatesError() {
        when(kafkaTemplate.send(eq(KafkaTopicConfig.ACCOUNT_MOVEMENT_REQUESTED_TOPIC), eq(MOVEMENT_ID), any()))
                .thenReturn(failed(new IllegalStateException("Kafka unavailable")));

        debitCardEventPublisher.publishMovementRequested(movement(), ACCOUNT_IDS)
                .test()
                .awaitDone(5, TimeUnit.SECONDS)
                .assertError(IllegalStateException.class)
                .assertError(error -> "Kafka unavailable".equals(error.getMessage()));
    }

    @Test
    void publishMovementRequested_whenSendThrows_propagatesError() {
        when(kafkaTemplate.send(eq(KafkaTopicConfig.ACCOUNT_MOVEMENT_REQUESTED_TOPIC), eq(MOVEMENT_ID), any()))
                .thenThrow(new IllegalStateException("Metadata not available"));

        debitCardEventPublisher.publishMovementRequested(movement(), ACCOUNT_IDS)
                .test()
                .awaitDone(5, TimeUnit.SECONDS)
                .assertError(IllegalStateException.class)
                .assertError(error -> "Metadata not available".equals(error.getMessage()));
    }

    private static CompletableFuture<SendResult<String, Object>> sent() {
        return CompletableFuture.completedFuture(new SendResult<>(null, null));
    }

    private static CompletableFuture<SendResult<String, Object>> failed(Throwable error) {
        return CompletableFuture.failedFuture(error);
    }

    private static DebitCard debitCard() {
        return DebitCard.builder()
                .id(CARD_ID)
                .cardNumber(CARD_NUMBER)
                .customerId("customer-1")
                .mainAccountId("account-1")
                .accountIds(ACCOUNT_IDS)
                .createdAt(LocalDateTime.now())
                .build();
    }

    private static DebitCardMovement movement() {
        return DebitCardMovement.builder()
                .id(MOVEMENT_ID)
                .debitCardId(CARD_ID)
                .amount(AMOUNT)
                .status(MovementStatus.PENDING)
                .date(LocalDateTime.now())
                .build();
    }
}
