package equipmentReservation.model.persistence;

import equipmentReservation.model.Condition;
import equipmentReservation.model.ConflictException;
import equipmentReservation.model.Equipment;
import equipmentReservation.model.InvalidOperationException;
import equipmentReservation.model.NotFoundException;
import equipmentReservation.model.OperationalStatus;
import equipmentReservation.model.ValidationException;
import equipmentReservation.model.admin.EquipmentAdminStore;
import equipmentReservation.model.admin.SettingsStore;
import equipmentReservation.util.DateTimes;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Objects;

/** Backs the administrator equipment and pickup settings services with SQLite. */
public final class SqliteAdminStore implements EquipmentAdminStore, SettingsStore {
    /**
     * The database used to start transactions and open connections.
     */
    private final Database database;
    /**
     * Reads and saves equipment within the active connection.
     */
    private final EquipmentRepository equipment;

    /**
     * Creates the SQLite store.
     * @param database the application database
     * @throws NullPointerException if the database is null
     */
    public SqliteAdminStore(Database database) {
        this.database = Objects.requireNonNull(database, "database");
        equipment = new EquipmentRepository(database);
    }

    /** {@inheritDoc} */
    @Override
    public Equipment find(String id) throws SQLException {
        try {
            return equipment.findById(id);
        } catch (NotFoundException missing) {
            return null;
        }
    }

    /** {@inheritDoc} */
    @Override
    public List<Equipment> findAll() throws SQLException {
        return equipment.findAll();
    }

    /** {@inheritDoc} */
    @Override
    public void insert(Equipment item) throws SQLException, ConflictException {
        database.inTransaction(connection -> {
            boolean exists;
            try {
                equipment.findById(connection, item.getId());
                exists = true;
            } catch (NotFoundException missing) {
                exists = false;
            }
            if (exists) {
                throw new ConflictException("Equipment ID " + item.getId() + " already exists.");
            }
            equipment.save(connection, item);
        });
    }

    /** {@inheritDoc} */
    @Override
    public void update(Equipment item) throws Exception {
        database.inTransaction(connection -> {
            Equipment existing = equipment.findById(connection, item.getId());
            if (!existing.isOperational() && item.isOperational()) {
                throw new InvalidOperationException("Use Return to Service to restore this item.");
            }
            if (existing.getOperationalStatus() != item.getOperationalStatus() && isCheckedOut(connection, item.getId())) {
                throw new InvalidOperationException("Record the return before changing this item's status.");
            }
            equipment.save(connection, item);
        });
    }

    /** {@inheritDoc} */
    @Override
    public Equipment returnToService(String id, Condition condition, String administrator, Instant time)
            throws Exception {
        if (condition != Condition.GOOD && condition != Condition.FAIR) {
            throw new ValidationException("Choose Good or Fair to return an item to service.");
        }
        Equipment[] restored = new Equipment[1];
        database.inTransaction(connection -> {
            Equipment existing = equipment.findById(connection, id);
            if (existing.isOperational()) {
                throw new InvalidOperationException("This item is already operational.");
            }
            try (PreparedStatement statement = connection.prepareStatement("""
                    SELECT 1 FROM maintenance_records
                    WHERE equipment_id = ? AND returned_to_service_at IS NULL
                    """)) {
                statement.setString(1, id);
                try (ResultSet rows = statement.executeQuery()) {
                    if (rows.next()) {
                        throw new InvalidOperationException("Close maintenance before restoring this item.");
                    }
                }
            }
            Equipment item = new Equipment(id, existing.getName(), existing.getCategory(),
                    existing.getDescription(), condition, OperationalStatus.OPERATIONAL);
            equipment.save(connection, item);
            try (PreparedStatement statement = connection.prepareStatement("""
                    INSERT INTO equipment_service_history (equipment_id, administrator, restored_at, condition)
                    VALUES (?, ?, ?, ?)
                    """)) {
                statement.setString(1, id);
                statement.setString(2, administrator);
                statement.setString(3, DateTimes.format(LocalDateTime.ofInstant(time, ZoneId.systemDefault())));
                statement.setString(4, condition.name());
                statement.executeUpdate();
            }
            restored[0] = item;
        });
        return restored[0];
    }

    /** {@inheritDoc} */
    @Override
    public Integer getPickupWindowMinutes() throws SQLException {
        try (Connection connection = database.getConnection()) {
            return getPickupWindowMinutes(connection);
        }
    }

    /**
     * Reads the pickup window using an open connection (FR-15).
     * @param connection the caller-owned database connection
     * @return the configured duration in minutes, or null if unset
     * @throws SQLException if the setting cannot be read
     */
    public Integer getPickupWindowMinutes(Connection connection) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                     "SELECT value FROM settings WHERE key = 'pickup_window_minutes'");
             ResultSet rows = statement.executeQuery()) {
            return rows.next() ? Integer.valueOf(rows.getString(1)) : null;
        }
    }

    /** {@inheritDoc} */
    @Override
    public void setPickupWindowMinutes(int minutes) throws SQLException {
        database.inTransaction(connection -> {
            try (PreparedStatement statement = connection.prepareStatement("""
                    INSERT INTO settings (key, value) VALUES ('pickup_window_minutes', ?)
                    ON CONFLICT (key) DO UPDATE SET value = excluded.value
                    """)) {
                statement.setString(1, Integer.toString(minutes));
                statement.executeUpdate();
            }
        });
    }

    /**
     * Checks whether an item has an open checkout.
     *
     * @param connection the open connection
     * @param id the equipment ID
     * @return true if the item is checked out and not yet returned
     * @throws SQLException if the checkout records cannot be read
     */
    private static boolean isCheckedOut(Connection connection, String id) throws SQLException {
        try (var statement = connection.prepareStatement("""
                SELECT 1 FROM checkouts c JOIN reservations r ON r.id = c.reservation_id
                WHERE r.equipment_id = ? AND c.returned_at IS NULL
                """)) {
            statement.setString(1, id);
            try (var rows = statement.executeQuery()) {
                return rows.next();
            }
        }
    }
}
