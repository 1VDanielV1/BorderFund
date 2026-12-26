package eu.summonerssky.borderfund;

import org.bukkit.configuration.ConfigurationSection;

/** Resolves material-specific settings with shared defaults. */
final class PricingRules {
    private PricingRules() {}

    static Threshold resolve(ConfigurationSection config, String material, double price) {
        long limit = config.getLong("contributions.thresholds." + material,
                config.getLong("contributions.default-threshold", 512));
        String shared = "contributions.overflow-percent";
        String override = "contributions.overflow-percent-by-material." + material;
        String path = config.contains(override) ? override : shared;
        Object percent = config.get(path, 10);
        if (!(percent instanceof Number value)
                || !Double.isFinite(value.doubleValue())
                || value.doubleValue() != value.intValue()
                || value.intValue() < 1 || value.intValue() > 100) {
            throw new IllegalArgumentException(path + " must be an integer from 1 to 100");
        }
        if (limit < 1) {
            throw new IllegalArgumentException("Invalid positive threshold for " + material);
        }
        return new Threshold(price, limit, value.intValue());
    }
}
