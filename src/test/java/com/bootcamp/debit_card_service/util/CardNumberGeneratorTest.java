package com.bootcamp.debit_card_service.util;

import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

class CardNumberGeneratorTest {

    private final CardNumberGenerator cardNumberGenerator = new CardNumberGenerator();

    @Test
    void generate_returnsSixteenDigits() {
        for (int i = 0; i < 100; i++) {
            assertThat(cardNumberGenerator.generate()).matches("\\d{16}");
        }
    }

    @Test
    void generate_returnsRandomNumbers() {
        Set<String> cardNumbers = IntStream.range(0, 20)
                .mapToObj(i -> cardNumberGenerator.generate())
                .collect(Collectors.toSet());

        assertThat(cardNumbers).hasSizeGreaterThan(1);
    }
}
