package com.bootcamp.debit_card_service.dto.response;

import com.bootcamp.debit_card_service.model.enums.MovementStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record DebitCardMovementResponse(
        String id,
        String debitCardId,
        BigDecimal amount,
        String description,
        MovementStatus status,
        String accountId,
        String message,
        LocalDateTime date
) {
}
