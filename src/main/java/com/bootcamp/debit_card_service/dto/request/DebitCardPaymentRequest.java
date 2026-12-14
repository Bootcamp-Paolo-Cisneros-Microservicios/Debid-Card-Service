package com.bootcamp.debit_card_service.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

public record DebitCardPaymentRequest(
        @NotNull @Positive BigDecimal amount,
        String description
) {
}
