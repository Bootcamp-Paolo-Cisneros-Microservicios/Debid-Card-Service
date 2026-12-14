package com.bootcamp.debit_card_service.event.dto;

import java.math.BigDecimal;
import java.util.List;

public record AccountMovementRequestedEvent(
        String requestId,
        String origin,
        String type,
        List<String> accountIds,
        BigDecimal amount
) {
    public static final String ORIGIN_DEBIT_CARD = "DEBIT_CARD";
    public static final String DEBIT = "DEBIT";
}
