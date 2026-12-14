package com.bootcamp.debit_card_service.event.listener;

import com.bootcamp.debit_card_service.config.KafkaTopicConfig;
import com.bootcamp.debit_card_service.event.dto.AccountBalanceUpdatedEvent;
import com.bootcamp.debit_card_service.event.dto.AccountCreatedEvent;
import com.bootcamp.debit_card_service.model.document.AccountSnapshot;
import com.bootcamp.debit_card_service.repository.AccountSnapshotRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class AccountEventsListener {

    private final AccountSnapshotRepository accountSnapshotRepository;

    @KafkaListener(topics = KafkaTopicConfig.ACCOUNT_CREATED_TOPIC)
    public void onAccountCreated(AccountCreatedEvent event) {
        log.info("Received AccountCreatedEvent for account {}", event.accountId());
        accountSnapshotRepository.findById(event.accountId())
                .defaultIfEmpty(AccountSnapshot.builder()
                        .accountId(event.accountId())
                        .balance(event.balance())
                        .build())
                .flatMap(snapshot -> {
                    snapshot.setAccountNumber(event.accountNumber());
                    snapshot.setCustomerId(event.customerId());
                    snapshot.setAccountType(event.accountType());
                    return accountSnapshotRepository.save(snapshot);
                })
                .ignoreElement()
                .blockingAwait();
    }

    @KafkaListener(topics = KafkaTopicConfig.ACCOUNT_BALANCE_UPDATED_TOPIC)
    public void onAccountBalanceUpdated(AccountBalanceUpdatedEvent event) {
        log.info("Received AccountBalanceUpdatedEvent for account {}", event.accountId());
        accountSnapshotRepository.findById(event.accountId())
                .defaultIfEmpty(AccountSnapshot.builder().accountId(event.accountId()).build())
                .flatMap(snapshot -> {
                    snapshot.setBalance(event.balance());
                    return accountSnapshotRepository.save(snapshot);
                })
                .ignoreElement()
                .blockingAwait();
    }
}
