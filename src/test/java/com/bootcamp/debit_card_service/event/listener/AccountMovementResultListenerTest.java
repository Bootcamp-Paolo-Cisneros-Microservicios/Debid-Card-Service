package com.bootcamp.debit_card_service.event.listener;

import com.bootcamp.debit_card_service.event.dto.AccountMovementResultEvent;
import com.bootcamp.debit_card_service.service.interfaces.DebitCardPaymentService;
import io.reactivex.rxjava3.core.Completable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AccountMovementResultListenerTest {

    @Mock
    private DebitCardPaymentService debitCardPaymentService;

    @InjectMocks
    private AccountMovementResultListener accountMovementResultListener;

    @Test
    void onMovementResult_whenOriginIsDebitCard_appliesResult() {
        AccountMovementResultEvent event = result("DEBIT_CARD");
        AtomicBoolean applied = new AtomicBoolean(false);
        when(debitCardPaymentService.applyMovementResult(event))
                .thenReturn(Completable.fromAction(() -> applied.set(true)));

        accountMovementResultListener.onMovementResult(event);

        verify(debitCardPaymentService).applyMovementResult(event);
        assertThat(applied).isTrue();
    }

    @Test
    void onMovementResult_whenOriginIsNotDebitCard_ignoresResult() {
        accountMovementResultListener.onMovementResult(result("YANKI"));

        verifyNoInteractions(debitCardPaymentService);
    }

    private static AccountMovementResultEvent result(String origin) {
        return new AccountMovementResultEvent("movement-1", origin, "DEBIT", true, "account-1", "Movement applied");
    }
}
