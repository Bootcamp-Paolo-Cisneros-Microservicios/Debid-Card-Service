package com.bootcamp.debit_card_service.event.listener;

import com.bootcamp.debit_card_service.event.dto.AccountBalanceUpdatedEvent;
import com.bootcamp.debit_card_service.event.dto.AccountCreatedEvent;
import com.bootcamp.debit_card_service.model.document.AccountSnapshot;
import com.bootcamp.debit_card_service.model.enums.AccountType;
import com.bootcamp.debit_card_service.repository.AccountSnapshotRepository;
import io.reactivex.rxjava3.core.Maybe;
import io.reactivex.rxjava3.core.Single;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AccountEventsListenerTest {

    private static final String ACCOUNT_ID = "account-1";
    private static final String ACCOUNT_NUMBER = "191-0000001";
    private static final String CUSTOMER_ID = "customer-1";
    private static final BigDecimal OPENING_BALANCE = new BigDecimal("100.00");
    private static final BigDecimal LATEST_BALANCE = new BigDecimal("60.00");

    @Mock
    private AccountSnapshotRepository accountSnapshotRepository;

    @InjectMocks
    private AccountEventsListener accountEventsListener;

    @Captor
    private ArgumentCaptor<AccountSnapshot> snapshotCaptor;

    @Test
    void onAccountCreated_whenSnapshotDoesNotExist_createsSnapshotWithOpeningBalance() {
        when(accountSnapshotRepository.findById(ACCOUNT_ID)).thenReturn(Maybe.empty());
        stubSave();

        accountEventsListener.onAccountCreated(accountCreated());

        verify(accountSnapshotRepository).save(snapshotCaptor.capture());
        assertThat(snapshotCaptor.getValue()).isEqualTo(fullSnapshot(OPENING_BALANCE));
    }

    @Test
    void onAccountCreated_whenBalanceUpdateArrivedFirst_keepsLatestBalance() {
        AccountSnapshot partialSnapshot = AccountSnapshot.builder()
                .accountId(ACCOUNT_ID)
                .balance(LATEST_BALANCE)
                .build();
        when(accountSnapshotRepository.findById(ACCOUNT_ID)).thenReturn(Maybe.just(partialSnapshot));
        stubSave();

        accountEventsListener.onAccountCreated(accountCreated());

        verify(accountSnapshotRepository).save(snapshotCaptor.capture());
        assertThat(snapshotCaptor.getValue()).isEqualTo(fullSnapshot(LATEST_BALANCE));
    }

    @Test
    void onAccountCreated_whenSaveFails_throwsSoTheEventCanBeRetried() {
        when(accountSnapshotRepository.findById(ACCOUNT_ID)).thenReturn(Maybe.empty());
        when(accountSnapshotRepository.save(any(AccountSnapshot.class)))
                .thenReturn(Single.error(new IllegalStateException("MongoDB unavailable")));

        assertThatThrownBy(() -> accountEventsListener.onAccountCreated(accountCreated()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("MongoDB unavailable");
    }

    @Test
    void onAccountBalanceUpdated_whenSnapshotExists_updatesOnlyBalance() {
        when(accountSnapshotRepository.findById(ACCOUNT_ID)).thenReturn(Maybe.just(fullSnapshot(OPENING_BALANCE)));
        stubSave();

        accountEventsListener.onAccountBalanceUpdated(new AccountBalanceUpdatedEvent(ACCOUNT_ID, LATEST_BALANCE));

        verify(accountSnapshotRepository).save(snapshotCaptor.capture());
        assertThat(snapshotCaptor.getValue()).isEqualTo(fullSnapshot(LATEST_BALANCE));
    }

    @Test
    void onAccountBalanceUpdated_whenAccountCreatedNotReceivedYet_createsSnapshotWithBalanceOnly() {
        when(accountSnapshotRepository.findById(ACCOUNT_ID)).thenReturn(Maybe.empty());
        stubSave();

        accountEventsListener.onAccountBalanceUpdated(new AccountBalanceUpdatedEvent(ACCOUNT_ID, LATEST_BALANCE));

        verify(accountSnapshotRepository).save(snapshotCaptor.capture());
        AccountSnapshot saved = snapshotCaptor.getValue();
        assertThat(saved.getAccountId()).isEqualTo(ACCOUNT_ID);
        assertThat(saved.getBalance()).isEqualByComparingTo(LATEST_BALANCE);
        assertThat(saved.getAccountNumber()).isNull();
        assertThat(saved.getCustomerId()).isNull();
        assertThat(saved.getAccountType()).isNull();
    }

    private void stubSave() {
        when(accountSnapshotRepository.save(any(AccountSnapshot.class)))
                .thenAnswer(invocation -> Single.just(invocation.getArgument(0)));
    }

    private static AccountCreatedEvent accountCreated() {
        return new AccountCreatedEvent(ACCOUNT_ID, ACCOUNT_NUMBER, CUSTOMER_ID, AccountType.SAVINGS, OPENING_BALANCE);
    }

    private static AccountSnapshot fullSnapshot(BigDecimal balance) {
        return AccountSnapshot.builder()
                .accountId(ACCOUNT_ID)
                .accountNumber(ACCOUNT_NUMBER)
                .customerId(CUSTOMER_ID)
                .accountType(AccountType.SAVINGS)
                .balance(balance)
                .build();
    }
}
