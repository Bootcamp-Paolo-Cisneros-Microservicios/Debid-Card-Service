package com.bootcamp.debit_card_service.dto.request;

import jakarta.validation.constraints.NotBlank;

import java.util.List;

public record DebitCardRequest(
        @NotBlank String customerId,
        @NotBlank String mainAccountId,
        List<@NotBlank String> additionalAccountIds
) {
}
