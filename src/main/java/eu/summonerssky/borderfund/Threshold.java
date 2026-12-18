package eu.summonerssky.borderfund;

import java.math.BigDecimal;

record Threshold(double price, long limit, int percent) {
    Threshold {
        if (limit < 1 || percent < 1 || percent > 100) {
            throw new IllegalArgumentException("Expected a positive threshold and overflow-percent in 1..100");
        }
    }

    long remaining(long contributed) {
        return Math.max(0, limit - contributed);
    }

    int reduced(long contributed, int amount) {
        return amount - (int) Math.min(remaining(contributed), amount);
    }

    BigDecimal points(long contributed, int amount) {
        int excess = reduced(contributed, amount);
        BigDecimal units = BigDecimal.valueOf(amount - excess)
                .add(BigDecimal.valueOf((long) excess * percent, 2));
        return BigDecimal.valueOf(price).multiply(units);
    }
}
