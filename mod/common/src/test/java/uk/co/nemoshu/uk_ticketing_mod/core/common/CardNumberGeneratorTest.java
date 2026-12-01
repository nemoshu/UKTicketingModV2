package uk.co.nemoshu.uk_ticketing_mod.core.common;

import org.junit.jupiter.api.Test;

import java.util.random.RandomGenerator;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CardNumberGeneratorTest {
    @Test
    void generatedCardNumbersMayStartWithZero() {
        CardNumberGenerator generator = new CardNumberGenerator(new FixedDigitGenerator(0, 1, 2, 3), 4);

        assertEquals("0123", generator.generate().value());
    }

    private static final class FixedDigitGenerator implements RandomGenerator {
        private final int[] digits;
        private int index;

        private FixedDigitGenerator(int... digits) {
            this.digits = digits;
        }

        @Override
        public long nextLong() {
            return 0;
        }

        @Override
        public int nextInt(int origin, int bound) {
            return digits[index++];
        }
    }
}
