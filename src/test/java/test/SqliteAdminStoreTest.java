package test;

import equipmentReservation.model.Condition;
import equipmentReservation.model.ConflictException;
import equipmentReservation.model.Equipment;
import equipmentReservation.model.OperationalStatus;
import equipmentReservation.model.User;
import equipmentReservation.model.admin.EquipmentService;
import equipmentReservation.model.admin.SettingsService;
import equipmentReservation.model.persistence.Database;
import equipmentReservation.model.persistence.SampleDataSeeder;
import equipmentReservation.model.persistence.SqliteAdminStore;
import equipmentReservation.model.persistence.UserRepository;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import equipmentReservation.util.DateTimes;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SqliteAdminStoreTest {
    @TempDir
    Path directory;

    @Test
    void restoresEquipmentAndSavesSettingsAcrossReopen() throws Exception {
        String file = directory.resolve("group9.db").toString();
        Database database = new Database(file);
        database.createSchema();
        new SampleDataSeeder(database).seedIfEmpty();
        User admin = new UserRepository(database).findByUsername("admin1");
        Instant restoredAt = Instant.parse("2026-12-01T16:00:00Z");
        Clock clock = Clock.fixed(restoredAt, ZoneId.systemDefault());
        SqliteAdminStore store = new SqliteAdminStore(database);
        EquipmentService equipment = new EquipmentService(store, () -> admin, clock);
        SettingsService settings = new SettingsService(store, () -> admin);

        Equipment item = new Equipment("INTEGRATION-1", "Camera", "Photo", "",
                Condition.DAMAGED, OperationalStatus.NON_OPERATIONAL);
        equipment.addEquipment(item);
        assertThrows(ConflictException.class, () -> equipment.addEquipment(item));
        assertThrows(SQLException.class,
                () -> store.returnToService(item.getId(), Condition.FAIR, "missing-user", restoredAt));
        assertFalse(equipment.getEquipment(item.getId()).isOperational());

        assertTrue(equipment.returnToService(item.getId(), Condition.FAIR).isOperational());
        assertEquals(30, settings.getPickupWindowMinutes());
        settings.setPickupWindowMinutes(45);

        Database reopened = new Database(file);
        reopened.createSchema();
        SqliteAdminStore reloaded = new SqliteAdminStore(reopened);
        assertEquals(45, reloaded.getPickupWindowMinutes());
        assertEquals(Condition.FAIR, reloaded.find(item.getId()).getCondition());
        try (var connection = reopened.getConnection();
             var statement = connection.prepareStatement("""
                     SELECT equipment_id, administrator, restored_at, condition
                     FROM equipment_service_history
                     """);
             var rows = statement.executeQuery()) {
            assertTrue(rows.next());
            assertEquals(item.getId(), rows.getString("equipment_id"));
            assertEquals(admin.getUsername(), rows.getString("administrator"));
            assertEquals(DateTimes.format(LocalDateTime.now(clock)), rows.getString("restored_at"));
            assertEquals("FAIR", rows.getString("condition"));
            assertFalse(rows.next());
        }
    }
}
