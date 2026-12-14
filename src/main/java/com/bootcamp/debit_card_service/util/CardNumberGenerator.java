package com.bootcamp.debit_card_service.util;

import org.springframework.stereotype.Component;

import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Collectors;

@Component
public class CardNumberGenerator {

    private static final int CARD_NUMBER_LENGTH = 16;

    public String generate() {
        return ThreadLocalRandom.current()
                .ints(CARD_NUMBER_LENGTH, 0, 10)
                .mapToObj(String::valueOf)
                .collect(Collectors.joining());
    }
}
