package equipmentReservation.model.admin;

import equipmentReservation.model.Condition;
import equipmentReservation.model.Equipment;
import equipmentReservation.model.InvalidOperationException;
import equipmentReservation.model.Reservation;
import equipmentReservation.model.ReservationStatus;
import equipmentReservation.model.Role;
import equipmentReservation.model.Session;
import equipmentReservation.model.ValidationException;
import equipmentReservation.model.persistence.Database;
import equipmentReservation.model.persistence.EquipmentRepository;
import equipmentReservation.model.persistence.ReservationRepository;
import equipmentReservation.model.persistence.SqliteAdminStore;
import equipmentReservation.util.DateTimes;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Administrator operations for reservations, circulation, and maintenance. */
public final class CirculationService {
    /** Opens connections and runs write transactions. */
    private final Database db;
    /** Identifies the account and enforces administrator access. */
    private final Session session;
    /** Supplies the time used for circulation rules. */
    private final Clock clock;
    /** Loads reservations and their related records. */
    private final ReservationRepository reservations;
    /** Loads equipment within the current connection. */
    private final EquipmentRepository equipment;
    /** Reads the pickup window from SQLite. */
    private final SqliteAdminStore settings;

    /**
     * Creates the administrator circulation service.
     * @param db the application database
     * @param session the session used to verify administrator access
     * @param clock the source of the current time
     */
    public CirculationService(Database db, Session session, Clock clock) {
        this.db = db;
        this.session = session;
        this.clock = clock;
        reservations = new ReservationRepository(db);
        equipment = new EquipmentRepository(db);
        settings = new SqliteAdminStore(db);
    }

    /**
     * A reservation with its pickup deadline and effective status.
     * @param reservation the stored reservation
     * @param deadline the earlier of the reservation end and the end of the pickup window
     * @param status the status shown to the administrator at the time of the search
     */
    public record Pickup(Reservation reservation, LocalDateTime deadline, ReservationStatus status) {}

    /**
     * An item that has been checked out and has yet to be returned.
     * @param reservation the associated reservation
     * @param checkoutTime the recorded checkout time
     * @param overdue the elapsed time after the scheduled end, or zero if still on time
     */
    public record OpenCheckout(Reservation reservation, LocalDateTime checkoutTime, Duration overdue) {}

    /**
     * An open maintenance record.
     * @param id the record ID
     * @param equipmentId the affected equipment ID
     * @param reason the reason entered by the administrator
     * @param startedAt the formatted start time
     */
    public record Maintenance(long id, String equipmentId, String reason, String startedAt) {}

    /**
     * Finds reservations matching a borrower, item, or reservation ID.
     * @param query the search text, or an empty string to match all reservations
     * @param status the effective status to match, or null for all statuses
     * @return matching reservations and their pickup deadlines
     * @throws Exception if administrator access is denied or reservations cannot be read
     */
    public List<Pickup> search(String query, ReservationStatus status) throws Exception {
        session.requireRole(Role.ADMIN);
        String needle = query.strip().toLowerCase(Locale.ROOT);
        LocalDateTime now = now();
        try (Connection conn = db.getConnection()) {
            int minutes = window(conn);
            return reservations.findAll(conn).stream()
                    .filter(r -> matches(r.getId(), needle) || matches(r.getBorrower().getUsername(), needle)
                            || matches(r.getItem().getId(), needle) || matches(r.getItem().getName(), needle))
                    .map(r -> pickup(r, minutes, now))
                    .filter(p -> status == null || p.status() == status)
                    .toList();
        }
    }

    /**
     * Checks out an available item against an active reservation within its pickup window.
     * @param id the reservation ID
     * @return the recorded checkout time
     * @throws Exception if access is denied, the reservation is ineligible, the item is unavailable, or the database operation fails
     */
    public LocalDateTime checkOut(String id) throws Exception {
        session.requireRole(Role.ADMIN);
        String admin = session.getCurrentUser().getUsername();
        LocalDateTime[] checkedOutAt = new LocalDateTime[1];
        db.inTransaction(conn -> {
            LocalDateTime now = now();
            Reservation reservation = reservations.findById(conn, id);
            Pickup pickup = pickup(reservation, window(conn), now);
            if (pickup.status() == ReservationStatus.EXPIRED) {
                if (reservation.getStatus() == ReservationStatus.ACTIVE) {
                    execute(conn, "UPDATE reservations SET status = 'EXPIRED' WHERE id = ?", id);
                }
                return;
            }
            if (pickup.status() != ReservationStatus.ACTIVE) {
                throw new InvalidOperationException("Select an active reservation to check out.");
            }
            if (now.isBefore(reservation.getStart())) {
                throw new InvalidOperationException("Pickup starts at " + DateTimes.format(reservation.getStart()) + ".");
            }
            Equipment item = reservation.getItem();
            if (!item.isOperational() || equipmentRestriction(conn, item.getId()) != null) {
                throw new InvalidOperationException("The item must be operational, out of maintenance, and available.");
            }
            execute(conn, """
                    INSERT INTO checkouts (reservation_id, checked_out_at, checked_out_by)
                    VALUES (?, ?, ?)
                    """, id, DateTimes.format(now), admin);
            execute(conn, "UPDATE reservations SET status = 'CHECKED_OUT' WHERE id = ?", id);
            checkedOutAt[0] = now;
        });
        if (checkedOutAt[0] == null) {
            throw new InvalidOperationException("Reservation " + id + " has expired.");
        }
        return checkedOutAt[0];
    }

    /**
     * Records a return and completes the associated reservation. A damaged return marks the item non-operational.
     * @param id the reservation ID
     * @param condition the condition observed at return
     * @return the recorded return time
     * @throws Exception if access is denied, no open checkout exists, the condition is missing, or the database operation fails
     */
    public LocalDateTime returnItem(String id, Condition condition) throws Exception {
        session.requireRole(Role.ADMIN);
        if (condition == null) {
            throw new ValidationException("Select a return condition.");
        }
        LocalDateTime now = now();
        db.inTransaction(conn -> {
            Reservation reservation = reservations.findById(conn, id);
            if (reservation.getStatus() != ReservationStatus.CHECKED_OUT
                    || execute(conn, """
                    UPDATE checkouts SET returned_at = ?, return_condition = ?
                    WHERE reservation_id = ? AND returned_at IS NULL
                    """, DateTimes.format(now), condition.name(), id) != 1) {
                throw new InvalidOperationException("This reservation has no open checkout.");
            }
            execute(conn, "UPDATE reservations SET status = 'COMPLETED' WHERE id = ?", id);
            execute(conn, """
                    UPDATE equipment SET condition = ?, operational_status =
                        CASE WHEN ? = 'DAMAGED' THEN 'NON_OPERATIONAL' ELSE operational_status END
                    WHERE id = ?
                    """, condition.name(), condition.name(), reservation.getItem().getId());
        });
        return now;
    }

    /**
     * Lists outstanding checkouts and calculates how long each overdue item has been out past its scheduled end.
     * @return open checkouts ordered by scheduled end time
     * @throws Exception if administrator access is denied or checkout records cannot be read
     */
    public List<OpenCheckout> openCheckouts() throws Exception {
        session.requireRole(Role.ADMIN);
        LocalDateTime now = now();
        List<OpenCheckout> result = new ArrayList<>();
        try (Connection conn = db.getConnection();
             var statement = conn.prepareStatement("""
                     SELECT c.reservation_id, c.checked_out_at FROM checkouts c
                     JOIN reservations r ON r.id = c.reservation_id
                     WHERE c.returned_at IS NULL ORDER BY r.end_time, r.id
                     """);
             var rows = statement.executeQuery()) {
            while (rows.next()) {
                Reservation reservation = reservations.findById(conn, rows.getString(1));
                Duration overdue = now.isAfter(reservation.getEnd())
                        ? Duration.between(reservation.getEnd(), now) : Duration.ZERO;
                result.add(new OpenCheckout(reservation, DateTimes.parse(rows.getString(2)), overdue));
            }
        }
        return result;
    }

    /**
     * Finds active reservations to show before opening maintenance for an item.
     * @param itemId the equipment ID
     * @return the active reservations affected by maintenance
     * @throws Exception if administrator access is denied or reservation records cannot be read
     */
    public List<Reservation> affectedReservations(String itemId) throws Exception {
        session.requireRole(Role.ADMIN);
        try (Connection conn = db.getConnection()) {
            return affectedReservations(conn, itemId);
        }
    }

    /**
     * Opens maintenance after the administrator confirms the affected reservations.
     * @param itemId the equipment ID
     * @param reason the reason for opening maintenance
     * @param confirmedIds the reservation IDs acknowledged by the administrator
     * @throws Exception if access is denied, the reason is blank, the item is unavailable for maintenance, the confirmed list is stale, or the database operation fails
     */
    public void openMaintenance(String itemId, String reason, List<String> confirmedIds) throws Exception {
        session.requireRole(Role.ADMIN);
        if (reason == null || reason.isBlank()) {
            throw new ValidationException("Enter a maintenance reason.");
        }
        db.inTransaction(conn -> {
            equipment.findById(conn, itemId);
            String restriction = equipmentRestriction(conn, itemId);
            if (restriction != null) {
                throw new InvalidOperationException(itemId + " is " + restriction + ".");
            }
            var currentIds = affectedReservations(conn, itemId).stream().map(Reservation::getId).toList();
            if (!confirmedIds.containsAll(currentIds)) {
                throw new InvalidOperationException("Active reservations changed. Review them again before confirming.");
            }
            execute(conn, """
                    INSERT INTO maintenance_records (equipment_id, reason, started_at)
                    VALUES (?, ?, ?)
                    """, itemId, reason.strip(), DateTimes.format(now()));
        });
    }

    /**
     * Records the end time for an open maintenance record.
     * @param id the maintenance record ID
     * @throws Exception if administrator access is denied, the record is missing or closed, or the database operation fails
     */
    public void closeMaintenance(long id) throws Exception {
        session.requireRole(Role.ADMIN);
        db.inTransaction(conn -> {
            if (execute(conn, """
                    UPDATE maintenance_records SET returned_to_service_at = ?
                    WHERE id = ? AND returned_to_service_at IS NULL
                    """, DateTimes.format(now()), Long.toString(id)) != 1) {
                throw new InvalidOperationException("This maintenance record is no longer open.");
            }
        });
    }

    /**
     * Lists maintenance records that are currently open.
     * @return open records ordered by start time
     * @throws Exception if administrator access is denied or maintenance records cannot be read
     */
    public List<Maintenance> openMaintenance() throws Exception {
        session.requireRole(Role.ADMIN);
        List<Maintenance> result = new ArrayList<>();
        try (Connection conn = db.getConnection();
             var statement = conn.prepareStatement("""
                     SELECT id, equipment_id, reason, started_at FROM maintenance_records
                     WHERE returned_to_service_at IS NULL ORDER BY started_at, id
                     """);
             var rows = statement.executeQuery()) {
            while (rows.next()) {
                result.add(new Maintenance(rows.getLong(1), rows.getString(2), rows.getString(3), rows.getString(4)));
            }
        }
        return result;
    }

    /**
     * Checks whether equipment is under maintenance or checked out using the caller's database connection.
     * @param conn the open database connection
     * @param id the equipment ID
     * @return the current restriction, or null if neither restriction applies
     * @throws SQLException if the equipment state cannot be read
     */
    public static String equipmentRestriction(Connection conn, String id) throws SQLException {
        try (var statement = conn.prepareStatement("""
                SELECT CASE
                    WHEN EXISTS (SELECT 1 FROM maintenance_records
                        WHERE equipment_id = ? AND returned_to_service_at IS NULL) THEN 'under maintenance'
                    WHEN EXISTS (SELECT 1 FROM checkouts c JOIN reservations r ON r.id = c.reservation_id
                        WHERE r.equipment_id = ? AND c.returned_at IS NULL) THEN 'checked out'
                END
                """)) {
            statement.setString(1, id);
            statement.setString(2, id);
            try (var rows = statement.executeQuery()) {
                return rows.next() ? rows.getString(1) : null;
            }
        }
    }

    /**
     * Finds active reservations that maintenance would affect.
     * @param conn the caller-owned connection
     * @param id the equipment ID
     * @return reservations still within the applicable pickup period or awaiting pickup
     * @throws Exception if the setting or reservations cannot be read
     */
    private List<Reservation> affectedReservations(Connection conn, String id) throws Exception {
        int minutes = window(conn);
        LocalDateTime now = now();
        return reservations.findActiveByEquipment(conn, id).stream()
                .filter(r -> pickup(r, minutes, now).status() == ReservationStatus.ACTIVE)
                .toList();
    }

    /**
     * Reads the pickup window on the current connection.
     * @param conn the caller-owned connection
     * @return the configured minutes, or 30 if unset
     * @throws SQLException if the setting cannot be read
     */
    private int window(Connection conn) throws SQLException {
        Integer saved = settings.getPickupWindowMinutes(conn);
        return saved == null ? 30 : saved;
    }

    /**
     * Reads the current local time at minute precision.
     * @return the current local date and time
     */
    private LocalDateTime now() {
        return LocalDateTime.now(clock).truncatedTo(ChronoUnit.MINUTES);
    }

    /**
     * Calculates the pickup deadline and effective status.
     * @param r the stored reservation
     * @param minutes the pickup window in minutes
     * @param now the time at which to evaluate expiration
     * @return the reservation with its deadline and effective status
     */
    private static Pickup pickup(Reservation r, int minutes, LocalDateTime now) {
        LocalDateTime deadline = r.getStart().plusMinutes(minutes);
        if (r.getEnd().isBefore(deadline)) {
            deadline = r.getEnd();
        }
        ReservationStatus status = r.getStatus();
        if (status == ReservationStatus.ACTIVE && !now.isBefore(deadline)) {
            status = ReservationStatus.EXPIRED;
        }
        return new Pickup(r, deadline, status);
    }

    /**
     * Tests whether lowercased text contains the query.
     * @param value the field to search
     * @param needle the lowercased query
     * @return true if the query occurs in the field
     */
    private static boolean matches(String value, String needle) {
        return value.toLowerCase(Locale.ROOT).contains(needle);
    }

    /**
     * Executes a parameterized update on the current connection.
     * @param conn the caller-owned connection
     * @param sql the update statement
     * @param values parameters in placeholder order
     * @return the number of affected rows
     * @throws SQLException if the statement fails
     */
    private static int execute(Connection conn, String sql, String... values) throws SQLException {
        try (PreparedStatement statement = conn.prepareStatement(sql)) {
            for (int i = 0; i < values.length; i++) {
                statement.setString(i + 1, values[i]);
            }
            return statement.executeUpdate();
        }
    }
}
