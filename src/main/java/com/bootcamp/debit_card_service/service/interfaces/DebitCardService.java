package com.bootcamp.debit_card_service.service.interfaces;

import com.bootcamp.debit_card_service.dto.response.DebitCardBalanceResponse;
import com.bootcamp.debit_card_service.dto.request.DebitCardRequest;
import com.bootcamp.debit_card_service.dto.response.DebitCardResponse;
import io.reactivex.rxjava3.core.Flowable;
import io.reactivex.rxjava3.core.Single;

public interface DebitCardService {

    Single<DebitCardResponse> create(DebitCardRequest debitCardRequest);

    Single<DebitCardResponse> findById(String id);

    Flowable<DebitCardResponse> findByCustomerId(String customerId);

    Single<DebitCardBalanceResponse> getBalance(String id);
}
