package eu.summonerssky.borderfund;

record Boost(int base, int minimum, int cost) {
    Boost {
        base = Math.max(1, base);
        minimum = Math.clamp(minimum, 1, base);
        cost = Math.max(1, cost);
    }

    long capacity() { return (long) (base - minimum) * cost; }

    int duration(long emeralds) {
        return base - (int) (Math.clamp(emeralds, 0L, capacity()) / cost);
    }

    String time(long emeralds) {
        int seconds = duration(emeralds);
        return (seconds / 60) + " min " + (seconds % 60) + " s";
    }
}
