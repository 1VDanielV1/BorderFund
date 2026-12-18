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

    private static void check(boolean passed) {
        if (!passed) throw new AssertionError();
    }
}
