package uk.co.nemoshu.uk_ticketing_mod.core.common;

import java.security.SecureRandom;
import java.util.Objects;
import java.util.random.RandomGenerator;

public final class CardNumberGenerator {
    private static final int DEFAULT_LENGTH = 10;

    private final RandomGenerator random;
    private final int length;

    public CardNumberGenerator() {
        this(new SecureRandom(), DEFAULT_LENGTH);
    }

    public CardNumberGenerator(RandomGenerator random, int length) {
        this.random = Objects.requireNonNull(random, "random");
        if (length < 4) {
            throw new IllegalArgumentException("card number length must be at least four digits");
        }
        this.length = length;
    }

    public CardNumber generate() {
        StringBuilder value = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            value.append(random.nextInt(0, 10));
        }
        return new CardNumber(value.toString());
    }
}
