package test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import equipmentReservation.controller.ReserveController;
import equipmentReservation.model.ValidationException;
import equipmentReservation.util.DateTimes;
import java.time.Duration;
import org.junit.jupiter.api.Test;

/**
 * Tests for the quick-duration buttons' calculations:
 * {@link ReserveController#extendEnd(String, String, Duration)} adds to the
 * current End so clicks add up, falling back to Start when End is unusable,
 * and {@link ReserveController#endAfter(String, Duration)} gives Start +
 * duration for Reset. Times use {@code YYYY-MM-DD HH:mm} (FR-39); an invalid
 * Start gives a clear error (NFR-04).
 */
class ReserveControllerTest {

    @Test
    void addsTheDurationToTheStart() throws ValidationException {
        assertEquals("2026-12-01 11:00", ReserveController.endAfter("2026-12-01 10:00", Duration.ofHours(1)));
        assertEquals("2026-12-01 14:30", ReserveController.endAfter("2026-12-01 10:30", Duration.ofHours(4)));
    }

    @Test
    void crossesMidnightAndMonthEnds() throws ValidationException {
        assertEquals("2026-12-02 00:30", ReserveController.endAfter("2026-12-01 22:30", Duration.ofHours(2)));
        assertEquals("2027-01-01 09:00", ReserveController.endAfter("2026-12-31 09:00", Duration.ofDays(1)));
        assertEquals("2026-03-01 08:00", ReserveController.endAfter("2026-02-28 08:00", Duration.ofDays(1)));
    }

    @Test
    void acceptsSurroundingSpaces() throws ValidationException {
        assertEquals("2026-12-01 12:00", ReserveController.endAfter(" 2026-12-01 10:00 ", Duration.ofHours(2)));
    }

    @Test
    void invalidStartIsRejectedWithTheFormat() {
        for (String bad : new String[] {"", "tomorrow", "2026-02-30 10:00", "2026-12-01"}) {
            ValidationException e = assertThrows(ValidationException.class,
                    () -> ReserveController.endAfter(bad, Duration.ofHours(1)));
            assertTrue(e.getMessage().contains(DateTimes.PATTERN), bad);
        }
    }

    @Test
    void clicksAddUpToTheCurrentEnd() throws ValidationException {
        String start = "2026-12-01 10:00";
        String end = ReserveController.extendEnd(start, "", Duration.ofDays(1));
        assertEquals("2026-12-02 10:00", end);
        for (int i = 0; i < 3; i++) {
            end = ReserveController.extendEnd(start, end, Duration.ofDays(1));
        }
        assertEquals("2026-12-05 10:00", end);
        assertEquals("2026-12-05 12:00", ReserveController.extendEnd(start, end, Duration.ofHours(2)));
    }

    @Test
    void unusableEndCountsFromStart() throws ValidationException {
        String start = "2026-12-01 10:00";
        assertEquals("2026-12-01 14:00", ReserveController.extendEnd(start, "not a time", Duration.ofHours(4)));
        assertEquals("2026-12-01 14:00", ReserveController.extendEnd(start, "2026-11-30 09:00", Duration.ofHours(4)));
        assertEquals("2026-12-01 14:00", ReserveController.extendEnd(start, "2026-12-01 10:00", Duration.ofHours(4)));
    }

    @Test
    void invalidStartIsRejectedEvenWithAValidEnd() {
        assertThrows(ValidationException.class,
                () -> ReserveController.extendEnd("soon", "2026-12-01 12:00", Duration.ofHours(1)));
    }
}
