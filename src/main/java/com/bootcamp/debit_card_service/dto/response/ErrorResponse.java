package com.bootcamp.debit_card_service.dto.response;

import java.time.LocalDateTime;

public record ErrorResponse(int status, String message, LocalDateTime timestamp) {
}
