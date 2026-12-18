package eu.summonerssky.borderfund;

import java.math.BigDecimal;
import java.math.RoundingMode;

record Expansion(double base, double maximum, double rate) {
    Expansion {
        if (!Double.isFinite(maximum)) maximum = base;
        maximum = Math.max(base, Math.min(59999968, maximum));
        if (!Double.isFinite(rate) || rate <= 0) rate = 0;
    }

    private BigDecimal room() {
        return BigDecimal.valueOf(maximum).subtract(BigDecimal.valueOf(base));
    }

    private BigDecimal raw(double points) {
        return BigDecimal.valueOf(points).multiply(BigDecimal.valueOf(rate));
    }

    double growth(double points) {
        return raw(points).min(room()).doubleValue();
    }

    boolean exceeds(double points) {
        return raw(points).compareTo(room()) > 0;
    }

    static double sum(double a, double b) {
        return BigDecimal.valueOf(a).add(BigDecimal.valueOf(b)).doubleValue();
    }

    static String format(double value) {
        return BigDecimal.valueOf(value).setScale(6, RoundingMode.HALF_UP)
                .stripTrailingZeros().toPlainString().replace('.', ',');
    }
}
