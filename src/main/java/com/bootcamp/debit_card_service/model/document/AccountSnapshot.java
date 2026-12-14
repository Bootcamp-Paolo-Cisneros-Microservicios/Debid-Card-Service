package com.bootcamp.debit_card_service.model.document;

import com.bootcamp.debit_card_service.model.enums.AccountType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "account_snapshots")
public class AccountSnapshot {

    @Id
    private String accountId;
    private String accountNumber;
    private String customerId;
    private AccountType accountType;
    private BigDecimal balance;
}
