package com.bootcamp.debit_card_service.exception.custom;

public class DebitCardNotFoundException extends RuntimeException {
    public DebitCardNotFoundException(String id) {
        super("Debit card not found with id: " + id);
    }
}
