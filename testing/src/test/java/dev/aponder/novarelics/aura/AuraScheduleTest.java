package dev.aponder.novarelics.aura;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** NR-025: aura update-ticks is measured in server ticks, independent of the global pass interval. */
class AuraScheduleTest {

    private static int renders(int updateTicks, int interval, int serverTicks) {
        int n = 0;
        for (long pass = 1; pass * interval <= serverTicks; pass++) if (AuraManager.isDue(updateTicks, pass, interval)) n++;
        return n;
    }

    @Test
    @DisplayName("NR-025 update-ticks: 8 renders every 8 server ticks with a 4-tick pass interval")
    void updateTicksAreServerTicks() {
        assertEquals(10, renders(8, 4, 80));   // was 5 (every 32 ticks) before the fix
        assertEquals(4, renders(20, 4, 80));
        assertEquals(20, renders(4, 4, 80));
    }

    @Test
    void smallerThanIntervalRendersEveryPass() {
        assertEquals(20, renders(1, 4, 80));
        assertEquals(20, renders(0, 4, 80));
    }

    @Test
    void nonMultipleIntervalsStillAverageOut() {
        assertEquals(8, renders(10, 4, 80)); // every 10 ticks over 80 ticks
    }
}
