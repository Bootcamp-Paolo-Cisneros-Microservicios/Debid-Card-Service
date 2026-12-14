package com.bootcamp.debit_card_service.service.impl;

import com.bootcamp.debit_card_service.dto.request.DebitCardPaymentRequest;
import com.bootcamp.debit_card_service.dto.response.DebitCardMovementResponse;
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
import com.bootcamp.debit_card_service.service.interfaces.DebitCardPaymentService;
import io.reactivex.rxjava3.core.Completable;
import io.reactivex.rxjava3.core.Flowable;
import io.reactivex.rxjava3.core.Single;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class DebitCardPaymentServiceImpl implements DebitCardPaymentService {

    private final DebitCardRepository debitCardRepository;
    private final DebitCardMovementRepository debitCardMovementRepository;
    private final DebitCardEventPublisher debitCardEventPublisher;
    private final DebitCardMapper debitCardMapper;

    @Override
    public Single<DebitCardMovementResponse> pay(String debitCardId, DebitCardPaymentRequest paymentRequest) {
        log.info("Paying {} with debit card {}", paymentRequest.amount(), debitCardId);
        return findDebitCard(debitCardId)
                .flatMap(debitCard -> debitCardMovementRepository
                        .save(buildPendingMovement(debitCardId, paymentRequest))
                        .flatMap(movement -> requestDebit(movement, debitCard.getAccountIds())))
                .map(debitCardMapper::toMovementResponse);
    }

    @Override
    public Single<DebitCardMovementResponse> findPayment(String debitCardId, String paymentId) {
        log.debug("Finding payment {} of debit card {}", paymentId, debitCardId);
        return debitCardMovementRepository.findByIdAndDebitCardId(paymentId, debitCardId)
                .switchIfEmpty(Single.error(new PaymentNotFoundException(paymentId)))
                .map(debitCardMapper::toMovementResponse);
    }

    @Override
    public Flowable<DebitCardMovementResponse> findLatestMovements(String debitCardId) {
        log.debug("Finding last 10 movements of debit card {}", debitCardId);
        return findDebitCard(debitCardId)
                .flatMapPublisher(debitCard ->
                        debitCardMovementRepository.findTop10ByDebitCardIdOrderByDateDesc(debitCardId))
                .map(debitCardMapper::toMovementResponse);
    }

    @Override
    public Completable applyMovementResult(AccountMovementResultEvent event) {
        return debitCardMovementRepository.findById(event.requestId())
                .doOnComplete(() -> log.warn("Debit card movement {} not found, result ignored", event.requestId()))
                .flatMapSingle(movement -> saveResult(movement, event))
                .ignoreElement();
    }

    private Single<DebitCardMovement> saveResult(DebitCardMovement movement, AccountMovementResultEvent event) {
        movement.setStatus(event.success() ? MovementStatus.COMPLETED : MovementStatus.FAILED);
        movement.setAccountId(event.accountId());
        movement.setMessage(event.message());
        return debitCardMovementRepository.save(movement)
                .doOnSuccess(saved -> log.info("Debit card movement {} is now {}", saved.getId(), saved.getStatus()));
    }

    private Single<DebitCardMovement> requestDebit(DebitCardMovement movement, List<String> accountIds) {
        return debitCardEventPublisher.publishMovementRequested(movement, accountIds)
                .andThen(Single.just(movement))
                .onErrorResumeNext(error -> {
                    movement.setStatus(MovementStatus.FAILED);
                    movement.setMessage("Payment request could not be sent");
                    return debitCardMovementRepository.save(movement)
                            .ignoreElement()
                            .andThen(Single.error(error));
                });
    }

    private Single<DebitCard> findDebitCard(String id) {
        return debitCardRepository.findById(id)
                .switchIfEmpty(Single.error(new DebitCardNotFoundException(id)));
    }

    private DebitCardMovement buildPendingMovement(String debitCardId, DebitCardPaymentRequest paymentRequest) {
        return DebitCardMovement.builder()
                .debitCardId(debitCardId)
                .amount(paymentRequest.amount())
                .description(paymentRequest.description())
                .status(MovementStatus.PENDING)
                .date(LocalDateTime.now())
                .build();
    }
}
