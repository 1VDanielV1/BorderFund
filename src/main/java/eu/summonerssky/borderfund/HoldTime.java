package eu.summonerssky.borderfund;

import java.util.StringJoiner;
import java.util.regex.Pattern;

/** Time at full diameter. Expansion and contraction have separate clocks. */
final class HoldTime {
    private static final Pattern INPUT = Pattern.compile("([0-9]+)([smhd])", Pattern.CASE_INSENSITIVE);

    private HoldTime() {}

    static long parse(String input) {
        var match = INPUT.matcher(input);
        if (!match.matches()) throw new IllegalArgumentException("Expected a time with a unit");
        int multiplier = switch (Character.toLowerCase(match.group(2).charAt(0))) {
            case 'd' -> 86400;
            case 'h' -> 3600;
            case 'm' -> 60;
            default -> 1;
        };
        long seconds = (long) Integer.parseInt(match.group(1)) * multiplier;
        if (seconds < 1 || seconds > Integer.MAX_VALUE) throw new IllegalArgumentException("Time out of range");
        return seconds;
    }

    static String display(long seconds) {
        StringJoiner parts = new StringJoiner(" ");
        if (seconds >= 3600) parts.add(seconds / 3600 + " h");
        if (seconds / 60 % 60 != 0) parts.add(seconds / 60 % 60 + " min");
        if (seconds % 60 != 0 || seconds == 0) parts.add(seconds % 60 + " s");
        return parts.toString();
    }
}
