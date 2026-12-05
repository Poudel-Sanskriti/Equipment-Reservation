package test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import equipmentReservation.model.AuthorizationException;
import equipmentReservation.model.Condition;
import equipmentReservation.model.InvalidOperationException;
import equipmentReservation.model.NotFoundException;
import equipmentReservation.model.Reservation;
import equipmentReservation.model.ReservationStatus;
import equipmentReservation.model.ReservationSystem;
import equipmentReservation.model.Session;
import equipmentReservation.model.admin.CirculationService;
import equipmentReservation.model.persistence.Database;
import equipmentReservation.model.persistence.ReservationRepository;
import equipmentReservation.model.persistence.SampleDataSeeder;
import equipmentReservation.model.persistence.SqliteAdminStore;
import equipmentReservation.model.persistence.UserRepository;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Tests cancelling reservations and the borrower's history (FR-18, FR-19). */
class CancellationHistoryTest {

    private static final ZoneId ZONE = ZoneId.systemDefault();
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 30, 9, 0);
    private static final LocalDateTime START = LocalDateTime.of(2026, 12, 1, 10, 0);

    @TempDir
    Path dir;

    private Database db;
    private UserRepository users;
    private ReservationSystem jsmith;
    private ReservationSystem mlee;
    private ReservationRepository reservations;
    private final List<String> events = new ArrayList<>();

    @BeforeEach
    void setUp() throws Exception {
        db = new Database(dir.resolve("cancel.db").toString());
        db.createSchema();
        new SampleDataSeeder(db).seedIfEmpty();
        users = new UserRepository(db);
        jsmith = signedIn("jsmith", "password1");
        mlee = signedIn("mlee", "password2");
        jsmith.addModelListener(e -> events.add(e.getActionCommand()));
        reservations = new ReservationRepository(db);
    }

    private ReservationSystem signedIn(String user, String password) throws Exception {
        Session session = new Session(users);
        session.signIn(user, password);
        return new ReservationSystem(db, session, Clock.fixed(NOW.atZone(ZONE).toInstant(), ZONE));
    }

    private void setStatus(Reservation r, String status) throws Exception {
        try (var conn = db.getConnection();
             var st = conn.prepareStatement("UPDATE reservations SET status = ? WHERE id = ?")) {
            st.setString(1, status);
            st.setString(2, r.getId());
            st.executeUpdate();
        }
    }

    private ReservationStatus status(Reservation r) throws Exception {
        return reservations.findById(r.getId()).getStatus();
    }

    @Test
    void borrowerCancelsOwnActiveReservationAndTheSlotIsFree() throws Exception {
        Reservation r = jsmith.reserve("EQ-004", START, START.plusHours(2));
        events.clear();
        jsmith.cancel(r.getId());
        assertEquals(ReservationStatus.CANCELLED, status(r));
        assertEquals(List.of(ReservationSystem.RESERVATIONS_CHANGED), events);
        mlee.reserve("EQ-004", START, START.plusHours(2));
    }

    @Test
    void cannotCancelSomeoneElsesReservation() throws Exception {
        Reservation r = mlee.reserve("EQ-004", START, START.plusHours(2));
        AuthorizationException e = assertThrows(AuthorizationException.class, () -> jsmith.cancel(r.getId()));
        assertEquals("You can only cancel your own reservations.", e.getMessage());
        assertEquals(ReservationStatus.ACTIVE, status(r));
    }

    @Test
    void onlyActiveReservationsCanBeCancelled() throws Exception {
        String[][] cases = {{"EXPIRED", "Expired"}, {"CHECKED_OUT", "Checked out"}, {"COMPLETED", "Completed"}};
        int day = 1;
        for (String[] c : cases) {
            Reservation r = jsmith.reserve("EQ-004", START.plusDays(day), START.plusDays(day).plusHours(1));
            day++;
            setStatus(r, c[0]);
            InvalidOperationException e = assertThrows(InvalidOperationException.class, () -> jsmith.cancel(r.getId()));
            assertEquals("Only active reservations can be cancelled (this one is " + c[1] + ").", e.getMessage());
            assertEquals(ReservationStatus.valueOf(c[0]), status(r));
        }
    }

    @Test
    void unknownReservationAndAdministratorAreRefused() throws Exception {
        assertThrows(NotFoundException.class, () -> jsmith.cancel("R-9999"));
        Reservation r = jsmith.reserve("EQ-004", START, START.plusHours(2));
        ReservationSystem admin = signedIn("admin1", "admin123");
        assertThrows(AuthorizationException.class, () -> admin.cancel(r.getId()));
        assertEquals(ReservationStatus.ACTIVE, status(r));
    }

    @Test
    void historyShowsOnlyMyReservationsInEveryStatus() throws Exception {
        Reservation mine = jsmith.reserve("EQ-004", START, START.plusHours(2));
        jsmith.cancel(mine.getId());
        jsmith.reserve("EQ-001", START, START.plusHours(2));
        mlee.reserve("EQ-002", START, START.plusHours(2));
        List<Reservation> history = jsmith.getMyReservations();
        assertEquals(2, history.size());
        assertTrue(history.stream().allMatch(r -> r.getBorrower().getUsername().equals("jsmith")));
        assertTrue(history.stream().anyMatch(r -> r.getStatus() == ReservationStatus.CANCELLED));
    }

    @Test
    void pickupWindowIsThirtyByDefaultOrTheSavedValue() throws Exception {
        assertEquals(30, jsmith.getPickupWindowMinutes());
        new SqliteAdminStore(db).setPickupWindowMinutes(45);
        assertEquals(45, jsmith.getPickupWindowMinutes());
    }

    @Test
    void historyIncludesCheckoutAndReturnTimes() throws Exception {
        Reservation done = jsmith.reserve("EQ-001", START, START.plusHours(2));
        Reservation open = jsmith.reserve("EQ-002", START, START.plusHours(2));
        Reservation waiting = jsmith.reserve("EQ-003", START, START.plusHours(2));
        Reservation other = mlee.reserve("EQ-004", START, START.plusHours(2));
        Session admin = new Session(users);
        admin.signIn("admin1", "admin123");
        CirculationService pickup = new CirculationService(db, admin, clockAt(START.plusMinutes(5)));
        pickup.checkOut(done.getId());
        pickup.checkOut(open.getId());
        pickup.checkOut(other.getId());
        new CirculationService(db, admin, clockAt(START.plusHours(1))).returnItem(done.getId(), Condition.GOOD);

        Map<String, ReservationSystem.CheckoutTimes> times = jsmith.getMyCheckoutTimes();
        assertEquals(new ReservationSystem.CheckoutTimes(START.plusMinutes(5), START.plusHours(1)),
                times.get(done.getId()));
        assertEquals(new ReservationSystem.CheckoutTimes(START.plusMinutes(5), null), times.get(open.getId()));
        assertFalse(times.containsKey(waiting.getId()));
        assertFalse(times.containsKey(other.getId()));
    }

    private static Clock clockAt(LocalDateTime time) {
        return Clock.fixed(time.atZone(ZONE).toInstant(), ZONE);
    }
}
