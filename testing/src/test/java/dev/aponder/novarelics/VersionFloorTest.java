package dev.aponder.novarelics;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The below-floor warning check (NR-002): only 1.x versions before 1.20 warn. */
class VersionFloorTest {

    @ParameterizedTest(name = "{0} -> below floor: {1}")
    @CsvSource({
            "1.19.4-R0.1-SNAPSHOT, true", "1.8.8-R0.1-SNAPSHOT, true", "1.20-R0.1-SNAPSHOT, false",
            "1.20.1-R0.1-SNAPSHOT, false", "1.21.11-R0.1-SNAPSHOT, false", "26.3-R0.1-SNAPSHOT, false",
            "26.3.build.200-stable, false", "26.4-R0.1-SNAPSHOT, false", "26.4.build.61-alpha, false", "1, true", "garbage, false", "1.x, false"})
    void floor(String version, boolean below) {
        assertEquals(below, NovaRelics.isBelowSupportedFloor(version));
    }
}
