package test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import acceptance.Performance;
import java.nio.file.Path;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * NFR-03: with 1,000 items and 5,000 reservations, 20 consecutive catalog searches
 * and 20 consecutive reservation checks each finish within 3 seconds. Tagged
 * "performance", so the normal test task skips it; run it with
 * {@code ./gradlew performanceTest}. The full report is written by acceptance test AT-12.
 */
@Tag("performance")
class PerformanceTest {

    @TempDir
    Path dir;

    @Test
    void searchesAndReservationChecksFinishWithinThreeSeconds() throws Exception {
        Performance.Result r = Performance.run(dir.resolve("performance.db"));
        System.out.println("NFR-03 on " + Performance.environment());
        for (Performance.Timings t : new Performance.Timings[] {r.search(), r.reserve()}) {
            System.out.printf("  %s, %d runs: min %.0f ms, average %.0f ms, max %.0f ms%n",
                    t.name(), t.millis().length, t.min(), t.avg(), t.max());
        }
        assertEquals(Performance.ITEMS, r.items());
        assertEquals(Performance.RESERVATIONS, r.reservations());
        assertEquals(Performance.RUNS, r.search().millis().length);
        assertEquals(Performance.RUNS, r.reserve().millis().length);
        assertTrue(r.search().passed(), "slowest catalog search: " + r.search().max() + " ms");
        assertTrue(r.reserve().passed(), "slowest reservation check: " + r.reserve().max() + " ms");
    }
}
