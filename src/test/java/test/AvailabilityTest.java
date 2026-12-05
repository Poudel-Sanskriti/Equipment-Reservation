package test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import equipmentReservation.model.AuthorizationException;
import equipmentReservation.model.Equipment;
import equipmentReservation.model.Reservation;
import equipmentReservation.model.ReservationStatus;
import equipmentReservation.model.ReservationSystem;
import equipmentReservation.model.Session;
import equipmentReservation.model.ValidationException;
import equipmentReservation.model.admin.CirculationService;
import equipmentReservation.model.persistence.Database;
import equipmentReservation.model.persistence.ReservationRepository;
import equipmentReservation.model.persistence.SampleDataSeeder;
import equipmentReservation.model.persistence.UserRepository;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Tests the catalog availability check for a requested period (FR-06, FR-07, FR-16). */
class AvailabilityTest {

    private static final ZoneId ZONE = ZoneId.systemDefault();
    private static final LocalDateTime START = LocalDateTime.of(2026, 12, 1, 10, 0);

    /** A clock the test can move forward. */
    private static final class MovableClock extends Clock {
        private Instant now;

        MovableClock(LocalDateTime time) {
            set(time);
        }

        void set(LocalDateTime time) {
            now = time.atZone(ZONE).toInstant();
        }

        @Override
        public ZoneId getZone() {
            return ZONE;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }

    @TempDir
    Path dir;

    private Database db;
    private UserRepository users;
    private MovableClock clock;
    private ReservationSystem jsmith;
    private List<Equipment> catalog;

    @BeforeEach
    void setUp() throws Exception {
        db = new Database(dir.resolve("availability.db").toString());
        db.createSchema();
        new SampleDataSeeder(db).seedIfEmpty();
        users = new UserRepository(db);
        clock = new MovableClock(START.minusHours(1));
        Session session = new Session(users);
        session.signIn("jsmith", "password1");
        jsmith = new ReservationSystem(db, session, clock);
        catalog = jsmith.searchCatalog("", null);
    }

    @Test
    void freePeriodLeavesOperationalItemsAvailable() throws Exception {
        Map<String, String> unavailable = jsmith.checkAvailability(catalog, START, START.plusHours(2));
        assertFalse(unavailable.containsKey("EQ-001"));
        assertEquals("non-operational", unavailable.get("EQ-005"));
    }

    @Test
    void overlappingReservationMakesItemUnavailableButAdjacentPeriodIsFree() throws Exception {
        jsmith.reserve("EQ-001", START, START.plusHours(2));

        Map<String, String> overlap = jsmith.checkAvailability(catalog, START.plusHours(1), START.plusHours(3));
        assertEquals("reserved from 2026-12-01 10:00 to 2026-12-01 12:00", overlap.get("EQ-001"));
        assertFalse(overlap.containsKey("EQ-002"));

        Map<String, String> adjacent = jsmith.checkAvailability(catalog, START.plusHours(2), START.plusHours(3));
        assertFalse(adjacent.containsKey("EQ-001"));
    }

    @Test
    void maintenanceAndCheckoutMakeItemUnavailable() throws Exception {
        Reservation r = jsmith.reserve("EQ-001", START, START.plusHours(1));
        Session admin = new Session(users);
        admin.signIn("admin1", "admin123");
        clock.set(START);
        CirculationService circulation = new CirculationService(db, admin, clock);
        circulation.checkOut(r.getId());
        circulation.openMaintenance("EQ-002", "Inspection", List.of());

        Map<String, String> unavailable = jsmith.checkAvailability(catalog, START.plusDays(1), START.plusDays(1).plusHours(1));
        assertEquals("checked out", unavailable.get("EQ-001"));
        assertEquals("under maintenance", unavailable.get("EQ-002"));
    }

    @Test
    void expiresOverdueReservationsBeforeChecking() throws Exception {
        Reservation r = jsmith.reserve("EQ-001", START, START.plusHours(2));
        clock.set(START.plusMinutes(31)); // past the 30-minute pickup deadline

        Map<String, String> unavailable = jsmith.checkAvailability(catalog, START.plusHours(1), START.plusHours(2));
        assertFalse(unavailable.containsKey("EQ-001"));
        assertEquals(ReservationStatus.EXPIRED, new ReservationRepository(db).findById(r.getId()).getStatus());
    }

    @Test
    void rejectsMissingOrBackwardsPeriod() {
        ValidationException missing = assertThrows(ValidationException.class,
                () -> jsmith.checkAvailability(catalog, null, START));
        assertEquals("Enter both a start and an end time to check availability.", missing.getMessage());
        ValidationException backwards = assertThrows(ValidationException.class,
                () -> jsmith.checkAvailability(catalog, START, START));
        assertEquals("End time must be later than the start time.", backwards.getMessage());
    }

    @Test
    void requiresSignIn() throws Exception {
        ReservationSystem nobody = new ReservationSystem(db, new Session(users), clock);
        assertThrows(AuthorizationException.class,
                () -> nobody.checkAvailability(catalog, START, START.plusHours(1)));
    }
}
