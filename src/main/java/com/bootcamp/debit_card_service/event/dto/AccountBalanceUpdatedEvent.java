package com.bootcamp.debit_card_service.event.dto;

import java.math.BigDecimal;

public record AccountBalanceUpdatedEvent(
        String accountId,
        BigDecimal balance
) {
}
