package com.bootcamp.debit_card_service.dto.response;

import java.time.LocalDateTime;
import java.util.List;

public record DebitCardResponse(
        String id,
        String cardNumber,
        String customerId,
        String mainAccountId,
        List<String> accountIds,
        LocalDateTime createdAt
) {
}
