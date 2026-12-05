package test;

import equipmentReservation.model.AuthorizationException;
import equipmentReservation.model.Condition;
import equipmentReservation.model.Equipment;
import equipmentReservation.model.InvalidOperationException;
import equipmentReservation.model.OperationalStatus;
import equipmentReservation.model.Reservation;
import equipmentReservation.model.ReservationStatus;
import equipmentReservation.model.ReservationSystem;
import equipmentReservation.model.Session;
import equipmentReservation.model.ValidationException;
import equipmentReservation.model.admin.CirculationService;
import equipmentReservation.model.admin.SettingsService;
import equipmentReservation.model.persistence.Database;
import equipmentReservation.model.persistence.EquipmentRepository;
import equipmentReservation.model.persistence.ReservationRepository;
import equipmentReservation.model.persistence.SampleDataSeeder;
import equipmentReservation.model.persistence.SqliteAdminStore;
import equipmentReservation.model.persistence.UserRepository;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class CirculationServiceTest {
    private static final LocalDateTime START = LocalDateTime.of(2026, 12, 1, 9, 0);
    private static final String ITEM = "EQ-001";

    @TempDir
    Path folder;
    private Database database;
    private Session session;
    private ReservationSystem borrower;
    private ReservationRepository reservations;
    private EquipmentRepository equipment;

    @BeforeEach
    void setUp() throws Exception {
        database = new Database(folder.resolve("circulation.db").toString());
        database.createSchema();
        new SampleDataSeeder(database).seedIfEmpty();
        UserRepository users = new UserRepository(database);
        session = new Session(users);
        session.signIn("admin1", "admin123");
        Session borrowerSession = new Session(users);
        borrowerSession.signIn("jsmith", "password1");
        borrower = new ReservationSystem(database, borrowerSession, clock(START.minusHours(1)));
        reservations = new ReservationRepository(database);
        equipment = new EquipmentRepository(database);
    }

    @Test
    void checksPickupWindowAndRecordsOverdueAndDamagedReturn() throws Exception {
        Reservation r = borrower.reserve(ITEM, START, START.plusHours(1));
        assertThrows(InvalidOperationException.class, () -> service(START.minusMinutes(1)).checkOut(r.getId()));
        assertEquals(1, service(START).search("jsmith", ReservationStatus.ACTIVE).size());
        assertEquals(START, service(START).checkOut(r.getId()));
        assertThrows(InvalidOperationException.class, () -> service(START).checkOut(r.getId()));
        assertThrows(InvalidOperationException.class,
                () -> service(START).openMaintenance(ITEM, "Inspection", List.of()));
        assertThrows(ValidationException.class,
                () -> borrower.reserve(ITEM, START.plusHours(2), START.plusHours(3)));

        LocalDateTime late = START.plusHours(1).plusMinutes(12);
        assertEquals(Duration.ofMinutes(12), service(late).openCheckouts().get(0).overdue());
        assertEquals(ReservationStatus.CHECKED_OUT, reservations.findById(r.getId()).getStatus());
        service(late).returnItem(r.getId(), Condition.DAMAGED);
        assertThrows(InvalidOperationException.class, () -> service(late).returnItem(r.getId(), Condition.GOOD));
        assertTrue(service(late).openCheckouts().isEmpty());
        assertEquals(ReservationStatus.COMPLETED, reservations.findById(r.getId()).getStatus());
        assertFalse(equipment.findById(ITEM).isOperational());
        assertEquals(Condition.DAMAGED, equipment.findById(ITEM).getCondition());

        Database reopened = new Database(folder.resolve("circulation.db").toString());
        reopened.createSchema();
        assertEquals(ReservationStatus.COMPLETED, new ReservationRepository(reopened).findById(r.getId()).getStatus());
    }

    @Test
    void rejectsCheckoutAtExactConfiguredDeadline() throws Exception {
        Reservation r = borrower.reserve(ITEM, START, START.plusHours(1));
        SettingsService settings = new SettingsService(new SqliteAdminStore(database), session::getCurrentUser);
        settings.setPickupWindowMinutes(15);
        assertThrows(InvalidOperationException.class, () -> service(START.plusMinutes(15)).checkOut(r.getId()));
        assertEquals(ReservationStatus.EXPIRED, reservations.findById(r.getId()).getStatus());
    }

    @Test
    void maintenanceRequiresAcknowledgmentAndKeepsReservations() throws Exception {
        Reservation r = borrower.reserve(ITEM, START, START.plusHours(1));
        CirculationService admin = service(START);
        assertEquals(r.getId(), admin.affectedReservations(ITEM).get(0).getId());
        assertThrows(InvalidOperationException.class, () -> admin.openMaintenance(ITEM, "Inspection", List.of()));
        admin.openMaintenance(ITEM, "Inspection", List.of(r.getId()));
        assertThrows(InvalidOperationException.class,
                () -> admin.openMaintenance(ITEM, "Duplicate", List.of(r.getId())));
        assertThrows(InvalidOperationException.class, () -> admin.checkOut(r.getId()));
        assertThrows(ValidationException.class,
                () -> borrower.reserve(ITEM, START.plusHours(2), START.plusHours(3)));
        assertEquals(ReservationStatus.ACTIVE, reservations.findById(r.getId()).getStatus());

        long id = admin.openMaintenance().get(0).id();
        admin.closeMaintenance(id);
        assertThrows(InvalidOperationException.class, () -> admin.closeMaintenance(id));
        assertTrue(admin.openMaintenance().isEmpty());
        assertEquals(ReservationStatus.ACTIVE, reservations.findById(r.getId()).getStatus());
        assertEquals(START, admin.checkOut(r.getId()));
    }

    @Test
    void failsAtomicallyWhenEquipmentUpdateFailsDuringReturn() throws Exception {
        Reservation r = borrower.reserve(ITEM, START, START.plusHours(1));
        CirculationService admin = service(START);
        admin.checkOut(r.getId());
        try (var conn = database.getConnection(); var statement = conn.createStatement()) {
            statement.execute("""
                    CREATE TRIGGER reject_equipment_return BEFORE UPDATE ON equipment
                    BEGIN SELECT RAISE(ABORT, 'test rollback'); END
                    """);
        }
        assertThrows(SQLException.class, () -> admin.returnItem(r.getId(), Condition.DAMAGED));
        assertEquals(ReservationStatus.CHECKED_OUT, reservations.findById(r.getId()).getStatus());
        assertEquals(r.getId(), admin.openCheckouts().get(0).reservation().getId());
        assertTrue(equipment.findById(ITEM).isOperational());
    }

    @Test
    void borrowerCannotUseCirculationActions() throws Exception {
        session.signOut();
        session.signIn("jsmith", "password1");
        CirculationService borrowerAdmin = service(START);
        assertThrows(AuthorizationException.class, () -> borrowerAdmin.search("", null));
        assertThrows(AuthorizationException.class, () -> borrowerAdmin.checkOut("R-1001"));
        assertThrows(AuthorizationException.class, () -> borrowerAdmin.returnItem("R-1001", Condition.GOOD));
        assertThrows(AuthorizationException.class, () -> borrowerAdmin.openMaintenance(ITEM, "Inspection", List.of()));
    }

    @Test
    void statusCannotBeEditedWhileCheckedOut() throws Exception {
        Reservation r = borrower.reserve(ITEM, START, START.plusHours(1));
        CirculationService admin = service(START);
        admin.checkOut(r.getId());
        SqliteAdminStore store = new SqliteAdminStore(database);
        Equipment item = equipment.findById(ITEM);

        InvalidOperationException error = assertThrows(InvalidOperationException.class,
                () -> store.update(copy(item, item.getName(), OperationalStatus.NON_OPERATIONAL)));
        assertEquals("Record the return before changing this item's status.", error.getMessage());
        assertTrue(equipment.findById(ITEM).isOperational());

        store.update(copy(item, "Renamed while out", OperationalStatus.OPERATIONAL));
        assertEquals("Renamed while out", equipment.findById(ITEM).getName());

        admin.returnItem(r.getId(), Condition.GOOD);
        store.update(copy(item, item.getName(), OperationalStatus.NON_OPERATIONAL));
        assertFalse(equipment.findById(ITEM).isOperational());
    }

    private CirculationService service(LocalDateTime time) {
        return new CirculationService(database, session, clock(time));
    }

    private static Clock clock(LocalDateTime time) {
        return Clock.fixed(time.toInstant(ZoneOffset.UTC), ZoneOffset.UTC);
    }

    private static Equipment copy(Equipment item, String name, OperationalStatus status) throws ValidationException {
        return new Equipment(item.getId(), name, item.getCategory(), item.getDescription(), item.getCondition(), status);
    }
}
