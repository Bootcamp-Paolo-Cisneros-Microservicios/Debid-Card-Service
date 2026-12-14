package com.bootcamp.debit_card_service.repository;

import com.bootcamp.debit_card_service.model.document.DebitCard;
import io.reactivex.rxjava3.core.Flowable;
import io.reactivex.rxjava3.core.Single;
import org.springframework.data.repository.reactive.RxJava3CrudRepository;

public interface DebitCardRepository extends RxJava3CrudRepository<DebitCard, String> {
    Flowable<DebitCard> findByCustomerId(String customerId);
    Single<Boolean> existsByCardNumber(String cardNumber);
}
