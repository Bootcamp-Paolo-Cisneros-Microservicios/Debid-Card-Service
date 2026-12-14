package com.bootcamp.debit_card_service.mapper;

import com.bootcamp.debit_card_service.dto.response.DebitCardBalanceResponse;
import com.bootcamp.debit_card_service.dto.response.DebitCardMovementResponse;
import com.bootcamp.debit_card_service.dto.response.DebitCardResponse;
import com.bootcamp.debit_card_service.model.document.AccountSnapshot;
import com.bootcamp.debit_card_service.model.document.DebitCard;
import com.bootcamp.debit_card_service.model.document.DebitCardMovement;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface DebitCardMapper {

    DebitCardResponse toDebitCardResponse(DebitCard debitCard);

    @Mapping(target = "debitCardId", source = "debitCard.id")
    @Mapping(target = "cardNumber", source = "debitCard.cardNumber")
    @Mapping(target = "mainAccountId", source = "debitCard.mainAccountId")
    @Mapping(target = "mainAccountNumber", source = "account.accountNumber")
    @Mapping(target = "balance", source = "account.balance")
    DebitCardBalanceResponse toBalanceResponse(DebitCard debitCard, AccountSnapshot account);

    DebitCardMovementResponse toMovementResponse(DebitCardMovement movement);
}
