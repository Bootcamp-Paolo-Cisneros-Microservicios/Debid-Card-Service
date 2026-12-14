package com.bootcamp.debit_card_service.model.document;

import com.bootcamp.debit_card_service.model.enums.MovementStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "debit_card_movements")
public class DebitCardMovement {

    @Id
    private String id;
    private String debitCardId;
    private BigDecimal amount;
    private String description;
    private MovementStatus status;
    private String accountId;
    private String message;
    private LocalDateTime date;
}
