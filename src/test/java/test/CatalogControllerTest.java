package test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import equipmentReservation.controller.CatalogController;
import org.junit.jupiter.api.Test;

/**
 * Tests which catalog period field is marked when the period is invalid, so the
 * error identifies the affected field (NFR-04, FR-06).
 */
class CatalogControllerTest {

    private static final String START = "2026-12-01 10:00";
    private static final String END = "2026-12-01 12:00";

    @Test
    void validOrEmptyPeriodMarksNothing() {
        assertNull(CatalogController.periodErrorField(START, END));
        assertNull(CatalogController.periodErrorField("", ""));
    }

    @Test
    void missingTimeMarksTheEmptyField() {
        assertEquals("start", CatalogController.periodErrorField("", END));
        assertEquals("end", CatalogController.periodErrorField(START, ""));
    }

    @Test
    void badFormatMarksThatField() {
        assertEquals("start", CatalogController.periodErrorField("tomorrow", END));
        assertEquals("end", CatalogController.periodErrorField(START, "2026-12-01"));
        assertEquals("start", CatalogController.periodErrorField("soon", "later"));
    }

    @Test
    void endNotAfterStartMarksTheEnd() {
        assertEquals("end", CatalogController.periodErrorField(START, START));
        assertEquals("end", CatalogController.periodErrorField(END, START));
    }
}
