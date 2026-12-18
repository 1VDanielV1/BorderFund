package eu.summonerssky.borderfund;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class HoldTimeTest {
    @Test
    void acceptsWholeDurationsRegardlessOfCase() {
        assertEquals(86400, HoldTime.parse("24H"));
        assertEquals(43200, HoldTime.parse("12h"));
        assertEquals(600, HoldTime.parse("10M"));
        assertEquals(600, HoldTime.parse("10m"));
        assertEquals(45, HoldTime.parse("45S"));
        assertEquals(172800, HoldTime.parse("2d"));
        assertEquals("24 h", HoldTime.display(86400));
        assertEquals("1 h 1 min 1 s", HoldTime.display(3661));
        assertEquals("0 s", HoldTime.display(0));
    }

    @Test
    void rejectsMalformedOrOverflowingTimes() {
        for (String value : new String[]{"", "h", "0m", "-2h", "1.5h", "24", "10 m", "1h30m",
                "4x", "99999999999999999999h", "2147483647d"}) {
            assertThrows(IllegalArgumentException.class, () -> HoldTime.parse(value), value);
        }
    }
}
