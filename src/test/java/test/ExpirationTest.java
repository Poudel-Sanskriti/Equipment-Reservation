package test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import equipmentReservation.model.ExpirationService;
import equipmentReservation.model.Reservation;
import equipmentReservation.model.ReservationStatus;
import equipmentReservation.model.ReservationSystem;
import equipmentReservation.model.Session;
import equipmentReservation.model.persistence.Database;
import equipmentReservation.model.persistence.ReservationRepository;
import equipmentReservation.model.persistence.SampleDataSeeder;
import equipmentReservation.model.persistence.SqliteAdminStore;
import equipmentReservation.model.persistence.UserRepository;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Tests reservation expiration after the pickup window (FR-15, FR-16, FR-17, FR-38). */
class ExpirationTest {

    private static final ZoneId ZONE = ZoneId.systemDefault();
    private static final LocalDateTime START = LocalDateTime.of(2026, 12, 1, 9, 0);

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
    private ReservationRepository reservations;
    private final List<String> events = new ArrayList<>();

    @BeforeEach
    void setUp() throws Exception {
        db = new Database(dir.resolve("exp.db").toString());
        db.createSchema();
        new SampleDataSeeder(db).seedIfEmpty();
        users = new UserRepository(db);
        clock = new MovableClock(START.minusHours(1));
        jsmith = borrower("jsmith", "password1");
        jsmith.addModelListener(e -> events.add(e.getActionCommand()));
        reservations = new ReservationRepository(db);
    }

    private ReservationSystem borrower(String user, String password) throws Exception {
        Session session = new Session(users);
        session.signIn(user, password);
        return new ReservationSystem(db, session, clock);
    }

    private ReservationStatus status(Reservation r) throws Exception {
        return reservations.findById(r.getId()).getStatus();
    }

    @Test
    void expiresExactlyAtTheEndOfThePickupWindow() throws Exception {
        Reservation r = jsmith.reserve("EQ-004", START, START.plusHours(3));
        clock.set(START.plusMinutes(29));
        assertEquals(0, jsmith.expireOverdue());
        assertEquals(ReservationStatus.ACTIVE, status(r));
        clock.set(START.plusMinutes(30));
        assertEquals(1, jsmith.expireOverdue());
        assertEquals(ReservationStatus.EXPIRED, status(r));
    }

    @Test
    void shortReservationExpiresAtItsEnd() throws Exception {
        Reservation r = jsmith.reserve("EQ-004", START, START.plusMinutes(10));
        assertEquals(START.plusMinutes(10), ExpirationService.pickupDeadline(r, 30));
        clock.set(START.plusMinutes(10));
        jsmith.expireOverdue();
        assertEquals(ReservationStatus.EXPIRED, status(r));
    }

    @Test
    void checkedOutReservationNeverExpires() throws Exception {
        Reservation r = jsmith.reserve("EQ-004", START, START.plusHours(3));
        try (var conn = db.getConnection();
             var st = conn.prepareStatement("UPDATE reservations SET status = 'CHECKED_OUT' WHERE id = ?")) {
            st.setString(1, r.getId());
            st.executeUpdate();
        }
        clock.set(START.plusHours(5));
        assertEquals(0, jsmith.expireOverdue());
        assertEquals(ReservationStatus.CHECKED_OUT, status(r));
    }

    @Test
    void longerWindowMovesTheDeadline() throws Exception {
        new SqliteAdminStore(db).setPickupWindowMinutes(60);
        Reservation r = jsmith.reserve("EQ-004", START, START.plusHours(3));
        clock.set(START.plusMinutes(45));
        jsmith.expireOverdue();
        assertEquals(ReservationStatus.ACTIVE, status(r));
        clock.set(START.plusMinutes(60));
        jsmith.expireOverdue();
        assertEquals(ReservationStatus.EXPIRED, status(r));
    }

    @Test
    void expiredSlotCanBeReservedAgain() throws Exception {
        jsmith.reserve("EQ-004", START, START.plusHours(3));
        clock.set(START.plusMinutes(30));
        ReservationSystem mlee = borrower("mlee", "password2");
        Reservation again = mlee.reserve("EQ-004", START.plusMinutes(30), START.plusHours(3));
        assertEquals(ReservationStatus.ACTIVE, status(again));
    }

    @Test
    void startupSweepExpiresReservationsAfterReopening() throws Exception {
        Reservation r = jsmith.reserve("EQ-004", START, START.plusHours(3));
        clock.set(START.plusHours(2));
        Database reopened = new Database(dir.resolve("exp.db").toString());
        reopened.createSchema();
        ReservationSystem afterRestart = new ReservationSystem(reopened, new Session(users), clock);
        assertEquals(1, afterRestart.expireOverdue());
        assertEquals(ReservationStatus.EXPIRED, status(r));
    }

    @Test
    void eventFiresOnlyWhenSomethingExpired() throws Exception {
        jsmith.reserve("EQ-004", START, START.plusHours(3));
        events.clear();
        jsmith.expireOverdue();
        assertTrue(events.isEmpty());
        clock.set(START.plusMinutes(30));
        jsmith.expireOverdue();
        assertEquals(List.of(ReservationSystem.RESERVATIONS_CHANGED), events);
    }

    @Test
    void myReservationsShowsExpiredStatus() throws Exception {
        Reservation r = jsmith.reserve("EQ-004", START, START.plusHours(3));
        clock.set(START.plusHours(1));
        Reservation listed = jsmith.getMyReservations().stream()
                .filter(x -> x.getId().equals(r.getId())).findFirst().orElseThrow();
        assertEquals(ReservationStatus.EXPIRED, listed.getStatus());
    }

    @Test
    void timerStartsAndStopsCleanly() {
        jsmith.startExpirationTimer();
        jsmith.stopExpirationTimer();
        jsmith.stopExpirationTimer();
    }
}
