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
    private final Database db;
    private final Session session;
    private final Clock clock;
    private final ReservationRepository reservations;
    private final EquipmentRepository equipment;
    private final SqliteAdminStore settings;

    public CirculationService(Database db, Session session, Clock clock) {
        this.db = db;
        this.session = session;
        this.clock = clock;
        reservations = new ReservationRepository(db);
        equipment = new EquipmentRepository(db);
        settings = new SqliteAdminStore(db);
    }

    public record Pickup(Reservation reservation, LocalDateTime deadline, ReservationStatus status) {}

    public record OpenCheckout(Reservation reservation, LocalDateTime checkoutTime, Duration overdue) {}

    public record Maintenance(long id, String equipmentId, String reason, String startedAt) {}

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

    public List<Reservation> affectedReservations(String itemId) throws Exception {
        session.requireRole(Role.ADMIN);
        try (Connection conn = db.getConnection()) {
            return affectedReservations(conn, itemId);
        }
    }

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

    /** Returns a live restriction, using the caller's connection for atomic reservation checks. */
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

    private List<Reservation> affectedReservations(Connection conn, String id) throws Exception {
        int minutes = window(conn);
        LocalDateTime now = now();
        return reservations.findActiveByEquipment(conn, id).stream()
                .filter(r -> pickup(r, minutes, now).status() == ReservationStatus.ACTIVE)
                .toList();
    }

    private int window(Connection conn) throws SQLException {
        Integer saved = settings.getPickupWindowMinutes(conn);
        return saved == null ? 30 : saved;
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock).truncatedTo(ChronoUnit.MINUTES);
    }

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

    private static boolean matches(String value, String needle) {
        return value.toLowerCase(Locale.ROOT).contains(needle);
    }

    private static int execute(Connection conn, String sql, String... values) throws SQLException {
        try (PreparedStatement statement = conn.prepareStatement(sql)) {
            for (int i = 0; i < values.length; i++) {
                statement.setString(i + 1, values[i]);
            }
            return statement.executeUpdate();
        }
    }
}
