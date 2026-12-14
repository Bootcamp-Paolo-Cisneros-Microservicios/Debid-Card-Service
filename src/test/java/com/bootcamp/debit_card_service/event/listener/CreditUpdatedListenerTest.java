package com.bootcamp.debit_card_service.event.listener;

import com.bootcamp.debit_card_service.event.dto.CreditUpdatedEvent;
import com.bootcamp.debit_card_service.model.document.CreditSnapshot;
import com.bootcamp.debit_card_service.repository.CreditSnapshotRepository;
import io.reactivex.rxjava3.core.Completable;
import io.reactivex.rxjava3.core.Single;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CreditUpdatedListenerTest {

    private static final String CREDIT_ID = "credit-1";
    private static final String CUSTOMER_ID = "customer-1";

    @Mock
    private CreditSnapshotRepository creditSnapshotRepository;

    @InjectMocks
    private CreditUpdatedListener creditUpdatedListener;

    @Captor
    private ArgumentCaptor<CreditSnapshot> snapshotCaptor;

    @Test
    void onCreditUpdated_whenCreditIsActive_savesSnapshot() {
        LocalDate dueDate = LocalDate.now().plusDays(15);
        when(creditSnapshotRepository.save(any(CreditSnapshot.class)))
                .thenAnswer(invocation -> Single.just(invocation.getArgument(0)));

        creditUpdatedListener.onCreditUpdated(
                new CreditUpdatedEvent(CREDIT_ID, CUSTOMER_ID, new BigDecimal("1200.00"), dueDate, false));

        verify(creditSnapshotRepository).save(snapshotCaptor.capture());
        assertThat(snapshotCaptor.getValue()).isEqualTo(CreditSnapshot.builder()
                .creditId(CREDIT_ID)
                .customerId(CUSTOMER_ID)
                .outstandingBalance(new BigDecimal("1200.00"))
                .dueDate(dueDate)
                .build());
        verify(creditSnapshotRepository, never()).deleteById(anyString());
    }

    @Test
    void onCreditUpdated_whenCreditIsDeleted_deletesSnapshot() {
        when(creditSnapshotRepository.deleteById(CREDIT_ID)).thenReturn(Completable.complete());

        creditUpdatedListener.onCreditUpdated(new CreditUpdatedEvent(CREDIT_ID, CUSTOMER_ID, null, null, true));

        verify(creditSnapshotRepository).deleteById(CREDIT_ID);
        verify(creditSnapshotRepository, never()).save(any(CreditSnapshot.class));
    }
}
