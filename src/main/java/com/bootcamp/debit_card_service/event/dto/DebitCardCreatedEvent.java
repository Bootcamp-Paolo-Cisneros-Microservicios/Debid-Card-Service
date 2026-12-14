package com.bootcamp.debit_card_service.event.dto;

public record DebitCardCreatedEvent(
        String debitCardId,
        String cardNumber,
        String customerId,
        String mainAccountId
) {
}
