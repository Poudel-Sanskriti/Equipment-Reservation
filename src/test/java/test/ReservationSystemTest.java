package test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import equipmentReservation.model.AuthorizationException;
import equipmentReservation.model.Equipment;
import equipmentReservation.model.NotFoundException;
import equipmentReservation.model.Reservation;
import equipmentReservation.model.ReservationConflictException;
import equipmentReservation.model.ReservationStatus;
import equipmentReservation.model.ReservationSystem;
import equipmentReservation.model.Session;
import equipmentReservation.model.ValidationException;
import equipmentReservation.model.persistence.Database;
import equipmentReservation.model.persistence.ReservationRepository;
import equipmentReservation.model.persistence.SampleDataSeeder;
import equipmentReservation.model.persistence.UserRepository;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Tests for {@link ReservationSystem}: catalog search (FR-04, FR-05), basic
 * reservations with the overlap rule (FR-08, FR-11, FR-13), the borrower's
 * own reservations (FR-19) and role checks (NFR-08). Uses the sample data.
 */
class ReservationSystemTest {

    private static final ZoneId ZONE = ZoneId.systemDefault();
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 30, 9, 15, 42);

    @TempDir
    Path dir;

    private Database db;
    private Session session;
    private ReservationSystem system;
    private final List<String> events = new ArrayList<>();

    @BeforeEach
    void setUp() throws Exception {
        db = new Database(dir.resolve("test.db").toString());
        db.createSchema();
        new SampleDataSeeder(db).seedIfEmpty();
        session = new Session(new UserRepository(db));
        system = new ReservationSystem(db, session, Clock.fixed(NOW.atZone(ZONE).toInstant(), ZONE));
        system.addModelListener(e -> events.add(e.getActionCommand()));
    }

    private static LocalDateTime at(int day, int hour) {
        return LocalDateTime.of(2026, 12, day, hour, 0);
    }

    private static List<String> ids(List<Equipment> items) {
        return items.stream().map(Equipment::getId).toList();
    }

    @Test
    void searchIsCaseInsensitiveAndPartial() throws Exception {
        session.signIn("jsmith", "password1");
        assertEquals(List.of("EQ-002"), ids(system.searchCatalog("macbook", null)));
        assertEquals(List.of("EQ-004", "EQ-005", "EQ-006", "EQ-013"), ids(system.searchCatalog("", "Camera")));
        assertEquals(24, system.searchCatalog("  ", null).size());
    }

    @Test
    void searchCombinesNameAndCategory() throws Exception {
        session.signIn("jsmith", "password1");
        assertEquals(List.of("EQ-001"), ids(system.searchCatalog("dell", "Laptop")));
        assertTrue(system.searchCatalog("dell", "Camera").isEmpty());
    }

    @Test
    void categoriesAreSortedAndDistinct() throws Exception {
        session.signIn("admin1", "admin123");
        assertEquals(List.of("Audio", "Calculator", "Camera", "Laptop", "Projector", "Tablet"), system.getCategories());
    }

    @Test
    void searchNeedsASignedInUser() {
        assertThrows(AuthorizationException.class, () -> system.searchCatalog("", null));
    }

    @Test
    void reserveCreatesAnActiveSavedReservation() throws Exception {
        session.signIn("jsmith", "password1");
        Reservation r = system.reserve("EQ-004", at(1, 10), at(1, 12));
        assertEquals("R-1001", r.getId());
        assertEquals(ReservationStatus.ACTIVE, r.getStatus());
        assertEquals("jsmith", r.getBorrower().getUsername());
        assertEquals(LocalDateTime.of(2026, 11, 30, 9, 15), r.getCreatedAt());
        assertEquals("EQ-004", new ReservationRepository(db).findById("R-1001").getItem().getId());
        assertEquals(List.of(ReservationSystem.RESERVATION_ADDED), events);
    }

    @Test
    void idsAreUnique() throws Exception {
        session.signIn("jsmith", "password1");
        Reservation a = system.reserve("EQ-004", at(1, 10), at(1, 12));
        Reservation b = system.reserve("EQ-004", at(2, 10), at(2, 12));
        assertNotEquals(a.getId(), b.getId());
    }

    @Test
    void endMustBeAfterStart() throws Exception {
        session.signIn("jsmith", "password1");
        assertThrows(ValidationException.class, () -> system.reserve("EQ-004", at(1, 12), at(1, 10)));
        assertThrows(ValidationException.class, () -> system.reserve("EQ-004", at(1, 12), at(1, 12)));
        assertThrows(ValidationException.class, () -> system.reserve("EQ-004", null, at(1, 12)));
        assertTrue(events.isEmpty());
    }

    @Test
    void overlappingReservationIsRejectedForTheSameItem() throws Exception {
        session.signIn("jsmith", "password1");
        system.reserve("EQ-004", at(1, 10), at(1, 12));
        session.signIn("mlee", "password2");
        ReservationConflictException e = assertThrows(ReservationConflictException.class,
                () -> system.reserve("EQ-004", at(1, 11), at(1, 13)));
        assertTrue(e.getMessage().contains("2026-12-01 10:00"), e.getMessage());
        assertThrows(ReservationConflictException.class, () -> system.reserve("EQ-004", at(1, 9), at(1, 15)));
        assertEquals(1, new ReservationRepository(db).findActiveByEquipment("EQ-004").size());
    }

    @Test
    void backToBackAndOtherItemsAreAllowed() throws Exception {
        session.signIn("jsmith", "password1");
        system.reserve("EQ-004", at(1, 10), at(1, 12));
        system.reserve("EQ-004", at(1, 12), at(1, 14));
        system.reserve("EQ-004", at(1, 8), at(1, 10));
        session.signIn("mlee", "password2"); // jsmith is at the 3-active limit (FR-10)
        system.reserve("EQ-006", at(1, 10), at(1, 12));
        assertEquals(3, new ReservationRepository(db).findActiveByEquipment("EQ-004").size());
    }

    @Test
    void unknownItemIsReported() throws Exception {
        session.signIn("jsmith", "password1");
        assertThrows(NotFoundException.class, () -> system.reserve("EQ-999", at(1, 10), at(1, 12)));
    }

    @Test
    void onlyBorrowersCanReserve() throws Exception {
        assertThrows(AuthorizationException.class, () -> system.reserve("EQ-004", at(1, 10), at(1, 12)));
        session.signIn("admin1", "admin123");
        assertThrows(AuthorizationException.class, () -> system.reserve("EQ-004", at(1, 10), at(1, 12)));
    }

    @Test
    void myReservationsShowsOnlyTheSignedInBorrowers() throws Exception {
        session.signIn("jsmith", "password1");
        system.reserve("EQ-004", at(2, 10), at(2, 12));
        system.reserve("EQ-001", at(1, 10), at(1, 12));
        session.signIn("mlee", "password2");
        system.reserve("EQ-009", at(1, 10), at(1, 12));
        assertEquals(List.of("R-1003"), system.getMyReservations().stream().map(Reservation::getId).toList());
        session.signIn("jsmith", "password1");
        assertEquals(List.of("EQ-001", "EQ-004"),
                system.getMyReservations().stream().map(r -> r.getItem().getId()).toList());
        session.signIn("admin1", "admin123");
        assertThrows(AuthorizationException.class, () -> system.getMyReservations());
    }

    @Test
    void overlapsFollowsTheBackToBackRule() throws Exception {
        session.signIn("jsmith", "password1");
        Reservation r = system.reserve("EQ-004", at(1, 10), at(1, 12));
        assertTrue(r.overlaps(at(1, 11), at(1, 13)));
        assertTrue(r.overlaps(at(1, 9), at(1, 15)));
        assertTrue(r.overlaps(at(1, 10), at(1, 12)));
        assertFalse(r.overlaps(at(1, 12), at(1, 14)));
        assertFalse(r.overlaps(at(1, 8), at(1, 10)));
    }

    @Test
    void nonOperationalItemsCannotBeReserved() throws Exception {
        session.signIn("jsmith", "password1");
        for (String id : new String[] {"EQ-005", "EQ-014"}) {
            ValidationException e = assertThrows(ValidationException.class,
                    () -> system.reserve(id, at(1, 10), at(1, 12)));
            assertTrue(e.getMessage().contains(id) && e.getMessage().contains("non-operational"), e.getMessage());
        }
        assertTrue(new ReservationRepository(db).findByBorrower("jsmith").isEmpty());
        assertTrue(events.isEmpty());
    }

    @Test
    void unavailableReasonNamesOnlyNonOperationalItems() throws Exception {
        session.signIn("jsmith", "password1");
        List<Equipment> all = system.searchCatalog("", null);
        Equipment nikon = all.stream().filter(e -> e.getId().equals("EQ-005")).findFirst().orElseThrow();
        Equipment canon = all.stream().filter(e -> e.getId().equals("EQ-004")).findFirst().orElseThrow();
        assertEquals(null, ReservationSystem.unavailableReason(canon));
        assertEquals("EQ-005 Nikon D3500 is non-operational and cannot be reserved.",
                ReservationSystem.unavailableReason(nikon));
    }

    @Test
    void startInThePastIsRejectedButNowIsAllowed() throws Exception {
        session.signIn("jsmith", "password1");
        LocalDateTime nowMinute = NOW.withSecond(0);
        ValidationException e = assertThrows(ValidationException.class,
                () -> system.reserve("EQ-004", nowMinute.minusMinutes(1), nowMinute.plusHours(1)));
        assertEquals("Start time cannot be in the past.", e.getMessage());
        assertTrue(events.isEmpty());
        system.reserve("EQ-004", nowMinute, nowMinute.plusHours(1));
    }

    @Test
    void reservationCanBeAtMostSevenDaysLong() throws Exception {
        session.signIn("jsmith", "password1");
        ValidationException e = assertThrows(ValidationException.class,
                () -> system.reserve("EQ-004", at(1, 10), at(8, 10).plusMinutes(1)));
        assertEquals("A reservation can be at most 7 days long.", e.getMessage());
        system.reserve("EQ-004", at(1, 10), at(8, 10));
    }

    @Test
    void borrowerCanHoldAtMostThreeActiveReservations() throws Exception {
        session.signIn("jsmith", "password1");
        system.reserve("EQ-001", at(1, 10), at(1, 12));
        system.reserve("EQ-002", at(1, 10), at(1, 12));
        system.reserve("EQ-003", at(1, 10), at(1, 12));
        events.clear();
        ValidationException e = assertThrows(ValidationException.class,
                () -> system.reserve("EQ-004", at(1, 10), at(1, 12)));
        assertEquals("You already have 3 active reservations (the maximum).", e.getMessage());
        assertTrue(events.isEmpty());
        assertEquals(3, new ReservationRepository(db).findByBorrower("jsmith").size());
        session.signIn("mlee", "password2");
        system.reserve("EQ-004", at(1, 10), at(1, 12));
    }

    @Test
    void onlyActiveReservationsCountTowardTheLimit() throws Exception {
        session.signIn("jsmith", "password1");
        Reservation first = system.reserve("EQ-001", at(1, 10), at(1, 12));
        system.reserve("EQ-002", at(1, 10), at(1, 12));
        system.reserve("EQ-003", at(1, 10), at(1, 12));
        try (var conn = db.getConnection();
             var st = conn.prepareStatement("UPDATE reservations SET status = 'CANCELLED' WHERE id = ?")) {
            st.setString(1, first.getId());
            st.executeUpdate();
        }
        system.reserve("EQ-004", at(1, 10), at(1, 12));
    }
}
