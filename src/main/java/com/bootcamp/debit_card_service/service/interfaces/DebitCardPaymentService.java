package com.bootcamp.debit_card_service.service.interfaces;

import com.bootcamp.debit_card_service.dto.response.DebitCardMovementResponse;
import com.bootcamp.debit_card_service.dto.request.DebitCardPaymentRequest;
import com.bootcamp.debit_card_service.event.dto.AccountMovementResultEvent;
import io.reactivex.rxjava3.core.Completable;
import io.reactivex.rxjava3.core.Flowable;
import io.reactivex.rxjava3.core.Single;

public interface DebitCardPaymentService {

    Single<DebitCardMovementResponse> pay(String debitCardId, DebitCardPaymentRequest paymentRequest);

    Single<DebitCardMovementResponse> findPayment(String debitCardId, String paymentId);

    Flowable<DebitCardMovementResponse> findLatestMovements(String debitCardId);

    Completable applyMovementResult(AccountMovementResultEvent event);
}
