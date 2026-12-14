package com.bootcamp.debit_card_service.repository;

import com.bootcamp.debit_card_service.model.document.AccountSnapshot;
import org.springframework.data.repository.reactive.RxJava3CrudRepository;

public interface AccountSnapshotRepository extends RxJava3CrudRepository<AccountSnapshot, String> {
}
