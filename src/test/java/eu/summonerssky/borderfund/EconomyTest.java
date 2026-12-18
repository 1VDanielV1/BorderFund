package eu.summonerssky.borderfund;

public class EconomyTest {
    @org.junit.jupiter.api.Test
    void emeraldThresholds() {
        Boost boost = new Boost(1800, 600, 8);
        check(boost.capacity() == 9600);
        check(boost.duration(0) == 1800);
        check(boost.duration(7) == 1800);
        check(boost.duration(8) == 1799);
        check(boost.duration(64) == 1792);
        check(boost.duration(4800) == 1200);
        check(boost.duration(9599) == 601);
        check(boost.duration(9600) == 600);
        check(boost.duration(Long.MAX_VALUE) == 600);
        check(new Boost(30, 600, 0).capacity() == 0);
    }

    @org.junit.jupiter.api.Test
    void diameterLimits() {
        Expansion expansion = new Expansion(5000, 6000, 2);
        check(expansion.growth(0) == 0);
        check(expansion.growth(2) == 4);
        check(expansion.growth(501) == 1000);
        check(!expansion.exceeds(500));
        check(expansion.exceeds(500.002));
        check(Expansion.sum(0.1, 0.2) == 0.3);
        check(new Expansion(7000, 6000, 2).growth(10) == 0);
        check(Expansion.format(0.002).equals("0,002"));
    }

    @org.junit.jupiter.api.Test
    void shippedPrices() throws java.io.IOException {
        var config = java.nio.file.Files.readAllLines(java.nio.file.Path.of("src/main/resources/config.yml"));
        var prices = new java.util.LinkedHashMap<String, Double>();
        var limits = new java.util.LinkedHashMap<String, Long>();
        boolean thresholds = false;
        for (String line : config) {
            if (line.equals("  thresholds:")) thresholds = true;
            if (line.matches("    [A-Z_]+: [0-9.]+")) {
                String[] pair = line.trim().split(": ");
                if (thresholds) limits.put(pair[0], Long.parseLong(pair[1]));
                else prices.put(pair[0], Double.parseDouble(pair[1]));
            }
        }
        check(config.contains("  blocks-per-point: 2.0"));
        Expansion border = new Expansion(1000, 6000, 2);
        double copper = prices.get("COPPER_INGOT");
        double iron = prices.get("IRON_INGOT");
        double gold = prices.get("GOLD_INGOT");
        check(copper * 32 == 1 && iron * 16 == 1 && gold * 8 == 1);
        check(prices.get("NETHERITE_INGOT") == 4 * (gold + prices.get("ANCIENT_DEBRIS")));
        check(prices.size() == 6);
        check(limits.keySet().equals(prices.keySet()));
        check(config.contains("  overflow-percent: 10"));
        prices.forEach((name, price) -> {
            Threshold rule = new Threshold(price, limits.get(name), 10);
            check(rule.points(0, 64).doubleValue() == price * 64);
            check(rule.points(rule.limit(), 64).doubleValue() == price * 64 / 10);
            check(rule.reduced(rule.limit() - 3, 64) == 61);
        });
        double previous = 0;
        for (double price : prices.values()) {
            check(price > previous);
            check(border.growth(price * 128) < 1000);
            previous = price;
        }
        check(border.growth(64 * (copper + iron + gold)) == 28);
        check(border.growth(13 * copper) == 0.8125);
    }

    @org.junit.jupiter.api.Test
    void splitPaymentsHaveNoAdvantage() {
        var diamonds = new Threshold(0.5, 512, 10);
        check(diamonds.points(0, 512).doubleValue() == 256);
        check(diamonds.points(511, 1).doubleValue() == 0.5);
        check(diamonds.points(512, 1).doubleValue() == 0.05);
        check(diamonds.points(500, 64).doubleValue() == 8.6);
        check(diamonds.reduced(500, 64) == 52);
        check(diamonds.remaining(9999) == 0);
        for (int split = 0; split <= 1024; split++) {
            var combined = diamonds.points(0, split).add(diamonds.points(split, 1024 - split));
            check(combined.compareTo(diamonds.points(0, 1024)) == 0);
        }
    }

    private static void check(boolean passed) {
        if (!passed) throw new AssertionError();
    }
}
