package com.bootcamp.debit_card_service.event.dto;

import com.bootcamp.debit_card_service.model.enums.AccountType;

import java.math.BigDecimal;

public record AccountCreatedEvent(
        String accountId,
        String accountNumber,
        String customerId,
        AccountType accountType,
        BigDecimal balance
) {
}
