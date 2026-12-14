package com.bootcamp.debit_card_service.service.impl;

import com.bootcamp.debit_card_service.dto.request.DebitCardPaymentRequest;
import com.bootcamp.debit_card_service.event.dto.AccountMovementResultEvent;
import com.bootcamp.debit_card_service.event.publisher.DebitCardEventPublisher;
import com.bootcamp.debit_card_service.exception.custom.DebitCardNotFoundException;
import com.bootcamp.debit_card_service.exception.custom.PaymentNotFoundException;
import com.bootcamp.debit_card_service.mapper.DebitCardMapper;
import com.bootcamp.debit_card_service.model.document.DebitCard;
import com.bootcamp.debit_card_service.model.document.DebitCardMovement;
import com.bootcamp.debit_card_service.model.enums.MovementStatus;
import com.bootcamp.debit_card_service.repository.DebitCardMovementRepository;
import com.bootcamp.debit_card_service.repository.DebitCardRepository;
import io.reactivex.rxjava3.core.Completable;
import io.reactivex.rxjava3.core.Flowable;
import io.reactivex.rxjava3.core.Maybe;
import io.reactivex.rxjava3.core.Single;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DebitCardPaymentServiceImplTest {

    private static final String CARD_ID = "card-1";
    private static final String MOVEMENT_ID = "movement-1";
    private static final String ADDITIONAL_ACCOUNT_ID = "account-2";
    private static final List<String> ACCOUNT_IDS = List.of("account-1", ADDITIONAL_ACCOUNT_ID);
    private static final BigDecimal AMOUNT = new BigDecimal("80.00");
    private static final String DESCRIPTION = "Groceries";

    @Mock
    private DebitCardRepository debitCardRepository;

    @Mock
    private DebitCardMovementRepository debitCardMovementRepository;

    @Mock
    private DebitCardEventPublisher debitCardEventPublisher;

    @Spy
    private DebitCardMapper debitCardMapper = Mappers.getMapper(DebitCardMapper.class);

    @InjectMocks
    private DebitCardPaymentServiceImpl debitCardPaymentService;

    @Captor
    private ArgumentCaptor<DebitCardMovement> movementCaptor;

    @Captor
    private ArgumentCaptor<List<String>> accountIdsCaptor;

    private final List<MovementStatus> savedStatuses = new ArrayList<>();

    @Test
    void pay_whenCommandIsPublished_returnsPendingMovement() {
        when(debitCardRepository.findById(CARD_ID)).thenReturn(Maybe.just(debitCard()));
        stubMovementSave();
        when(debitCardEventPublisher.publishMovementRequested(any(DebitCardMovement.class), any()))
                .thenReturn(Completable.complete());

        debitCardPaymentService.pay(CARD_ID, new DebitCardPaymentRequest(AMOUNT, DESCRIPTION))
                .test()
                .assertNoErrors()
                .assertValue(response -> MOVEMENT_ID.equals(response.id())
                        && CARD_ID.equals(response.debitCardId())
                        && response.status() == MovementStatus.PENDING
                        && AMOUNT.equals(response.amount())
                        && DESCRIPTION.equals(response.description()));

        assertThat(savedStatuses).containsExactly(MovementStatus.PENDING);
        verify(debitCardEventPublisher).publishMovementRequested(movementCaptor.capture(), accountIdsCaptor.capture());
        DebitCardMovement published = movementCaptor.getValue();
        assertThat(published.getId()).isEqualTo(MOVEMENT_ID);
        assertThat(published.getDebitCardId()).isEqualTo(CARD_ID);
        assertThat(published.getAmount()).isEqualByComparingTo(AMOUNT);
        assertThat(published.getDate()).isNotNull();
        assertThat(accountIdsCaptor.getValue()).isEqualTo(ACCOUNT_IDS);
    }

    @Test
    void pay_whenCommandCannotBePublished_marksMovementFailedAndPropagatesError() {
        when(debitCardRepository.findById(CARD_ID)).thenReturn(Maybe.just(debitCard()));
        stubMovementSave();
        when(debitCardEventPublisher.publishMovementRequested(any(DebitCardMovement.class), any()))
                .thenReturn(Completable.error(new IllegalStateException("Kafka unavailable")));

        debitCardPaymentService.pay(CARD_ID, new DebitCardPaymentRequest(AMOUNT, DESCRIPTION))
                .test()
                .assertError(IllegalStateException.class)
                .assertError(error -> "Kafka unavailable".equals(error.getMessage()));

        assertThat(savedStatuses).containsExactly(MovementStatus.PENDING, MovementStatus.FAILED);
        verify(debitCardMovementRepository, times(2)).save(movementCaptor.capture());
        DebitCardMovement failed = movementCaptor.getValue();
        assertThat(failed.getId()).isEqualTo(MOVEMENT_ID);
        assertThat(failed.getStatus()).isEqualTo(MovementStatus.FAILED);
        assertThat(failed.getMessage()).isEqualTo("Payment request could not be sent");
    }

    @Test
    void pay_whenCardDoesNotExist_failsWithNotFound() {
        when(debitCardRepository.findById(CARD_ID)).thenReturn(Maybe.empty());

        debitCardPaymentService.pay(CARD_ID, new DebitCardPaymentRequest(AMOUNT, DESCRIPTION))
                .test()
                .assertError(DebitCardNotFoundException.class);

        verifyNoInteractions(debitCardMovementRepository, debitCardEventPublisher);
    }

    @Test
    void findPayment_whenPaymentExists_returnsMovement() {
        when(debitCardMovementRepository.findByIdAndDebitCardId(MOVEMENT_ID, CARD_ID))
                .thenReturn(Maybe.just(movement(MOVEMENT_ID, MovementStatus.COMPLETED)));

        debitCardPaymentService.findPayment(CARD_ID, MOVEMENT_ID)
                .test()
                .assertValue(response -> MOVEMENT_ID.equals(response.id())
                        && response.status() == MovementStatus.COMPLETED);
    }

    @Test
    void findPayment_whenPaymentDoesNotBelongToCard_failsWithNotFound() {
        when(debitCardMovementRepository.findByIdAndDebitCardId(MOVEMENT_ID, CARD_ID)).thenReturn(Maybe.empty());

        debitCardPaymentService.findPayment(CARD_ID, MOVEMENT_ID)
                .test()
                .assertError(PaymentNotFoundException.class)
                .assertError(error -> ("Payment not found with id: " + MOVEMENT_ID).equals(error.getMessage()));
    }

    @Test
    void findLatestMovements_whenCardExists_returnsMovements() {
        when(debitCardRepository.findById(CARD_ID)).thenReturn(Maybe.just(debitCard()));
        when(debitCardMovementRepository.findTop10ByDebitCardIdOrderByDateDesc(CARD_ID)).thenReturn(Flowable.just(
                movement("movement-2", MovementStatus.PENDING),
                movement(MOVEMENT_ID, MovementStatus.COMPLETED)));

        debitCardPaymentService.findLatestMovements(CARD_ID)
                .test()
                .assertValueCount(2)
                .assertValueAt(0, response -> "movement-2".equals(response.id()))
                .assertValueAt(1, response -> MOVEMENT_ID.equals(response.id()))
                .assertComplete();
    }

    @Test
    void findLatestMovements_whenCardDoesNotExist_failsWithNotFound() {
        when(debitCardRepository.findById(CARD_ID)).thenReturn(Maybe.empty());

        debitCardPaymentService.findLatestMovements(CARD_ID)
                .test()
                .assertError(DebitCardNotFoundException.class);

        verifyNoInteractions(debitCardMovementRepository);
    }

    @Test
    void applyMovementResult_whenDebitSucceeded_marksMovementCompleted() {
        when(debitCardMovementRepository.findById(MOVEMENT_ID))
                .thenReturn(Maybe.just(movement(MOVEMENT_ID, MovementStatus.PENDING)));
        when(debitCardMovementRepository.save(any(DebitCardMovement.class)))
                .thenAnswer(invocation -> Single.just(invocation.getArgument(0)));

        debitCardPaymentService.applyMovementResult(result(true, ADDITIONAL_ACCOUNT_ID, "Movement applied"))
                .test()
                .assertComplete()
                .assertNoErrors();

        verify(debitCardMovementRepository).save(movementCaptor.capture());
        DebitCardMovement saved = movementCaptor.getValue();
        assertThat(saved.getStatus()).isEqualTo(MovementStatus.COMPLETED);
        assertThat(saved.getAccountId()).isEqualTo(ADDITIONAL_ACCOUNT_ID);
        assertThat(saved.getMessage()).isEqualTo("Movement applied");
    }

    @Test
    void applyMovementResult_whenDebitFailed_marksMovementFailed() {
        when(debitCardMovementRepository.findById(MOVEMENT_ID))
                .thenReturn(Maybe.just(movement(MOVEMENT_ID, MovementStatus.PENDING)));
        when(debitCardMovementRepository.save(any(DebitCardMovement.class)))
                .thenAnswer(invocation -> Single.just(invocation.getArgument(0)));

        debitCardPaymentService.applyMovementResult(result(false, null, "Insufficient balance in linked accounts"))
                .test()
                .assertComplete()
                .assertNoErrors();

        verify(debitCardMovementRepository).save(movementCaptor.capture());
        DebitCardMovement saved = movementCaptor.getValue();
        assertThat(saved.getStatus()).isEqualTo(MovementStatus.FAILED);
        assertThat(saved.getAccountId()).isNull();
        assertThat(saved.getMessage()).isEqualTo("Insufficient balance in linked accounts");
    }

    @Test
    void applyMovementResult_whenMovementIsUnknown_ignoresResult() {
        when(debitCardMovementRepository.findById(MOVEMENT_ID)).thenReturn(Maybe.empty());

        debitCardPaymentService.applyMovementResult(result(true, ADDITIONAL_ACCOUNT_ID, "Movement applied"))
                .test()
                .assertComplete()
                .assertNoErrors();

        verify(debitCardMovementRepository, never()).save(any(DebitCardMovement.class));
    }

    private void stubMovementSave() {
        when(debitCardMovementRepository.save(any(DebitCardMovement.class))).thenAnswer(invocation -> {
            DebitCardMovement movement = invocation.getArgument(0);
            movement.setId(MOVEMENT_ID);
            savedStatuses.add(movement.getStatus());
            return Single.just(movement);
        });
    }

    private static DebitCard debitCard() {
        return DebitCard.builder()
                .id(CARD_ID)
                .cardNumber("4000123456789010")
                .customerId("customer-1")
                .mainAccountId("account-1")
                .accountIds(ACCOUNT_IDS)
                .createdAt(LocalDateTime.now())
                .build();
    }

    private static DebitCardMovement movement(String id, MovementStatus status) {
        return DebitCardMovement.builder()
                .id(id)
                .debitCardId(CARD_ID)
                .amount(AMOUNT)
                .description(DESCRIPTION)
                .status(status)
                .date(LocalDateTime.now())
                .build();
    }

    private static AccountMovementResultEvent result(boolean success, String accountId, String message) {
        return new AccountMovementResultEvent(MOVEMENT_ID, "DEBIT_CARD", "DEBIT", success, accountId, message);
    }
}
