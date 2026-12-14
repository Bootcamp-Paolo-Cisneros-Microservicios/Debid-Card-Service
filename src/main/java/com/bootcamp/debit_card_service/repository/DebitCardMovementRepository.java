package com.bootcamp.debit_card_service.repository;

import com.bootcamp.debit_card_service.model.document.DebitCardMovement;
import io.reactivex.rxjava3.core.Flowable;
import io.reactivex.rxjava3.core.Maybe;
import org.springframework.data.repository.reactive.RxJava3CrudRepository;

public interface DebitCardMovementRepository extends RxJava3CrudRepository<DebitCardMovement, String> {
    Maybe<DebitCardMovement> findByIdAndDebitCardId(String id, String debitCardId);
    Flowable<DebitCardMovement> findTop10ByDebitCardIdOrderByDateDesc(String debitCardId);
}
