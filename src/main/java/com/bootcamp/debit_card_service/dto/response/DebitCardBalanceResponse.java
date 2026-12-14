package com.bootcamp.debit_card_service.dto.response;

import java.math.BigDecimal;

public record DebitCardBalanceResponse(
        String debitCardId,
        String cardNumber,
        String mainAccountId,
        String mainAccountNumber,
        BigDecimal balance
) {
}
