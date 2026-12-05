package equipmentReservation.model;

import equipmentReservation.model.persistence.ReservationRepository;
import equipmentReservation.model.persistence.SqliteAdminStore;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Objects;

/**
 * Expires reservations that were not picked up in time (FR-15, FR-16, FR-17).
 * A reservation is picked up late when the current time reaches its pickup
 * deadline, {@code min(end, start + pickup window)}. This class is the one
 * place that rule lives; the checkout screen uses the same deadline.
 */
public class ExpirationService {

    /** Pickup window used when none has been saved (FR-15). */
    public static final int DEFAULT_WINDOW_MINUTES = 30;

    /** Reads the reservations to check. */
    private final ReservationRepository reservations;

    /** Reads the saved pickup window. */
    private final SqliteAdminStore settings;

    /** Source of the current time. */
    private final Clock clock;

    /**
     * Creates the service.
     *
     * @param reservations reads the reservations to check
     * @param settings     reads the saved pickup window
     * @param clock        source of the current time
     */
    public ExpirationService(ReservationRepository reservations, SqliteAdminStore settings, Clock clock) {
        this.reservations = Objects.requireNonNull(reservations, "reservations");
        this.settings = Objects.requireNonNull(settings, "settings");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    /**
     * Returns the latest time a reservation can be picked up (FR-15).
     *
     * @param reservation   the reservation
     * @param windowMinutes the pickup window in minutes
     * @return the earlier of the reservation's end and its start plus the window
     */
    public static LocalDateTime pickupDeadline(Reservation reservation, int windowMinutes) {
        LocalDateTime byWindow = reservation.getStart().plusMinutes(windowMinutes);
        return reservation.getEnd().isBefore(byWindow) ? reservation.getEnd() : byWindow;
    }

    /**
     * Marks every active reservation whose pickup deadline has passed as
     * expired, using the caller's connection (FR-16). Checked-out and final
     * reservations are never changed.
     *
     * @param conn the caller-owned connection, usually inside a transaction
     * @return how many reservations were expired
     * @throws SQLException if the reservations or the pickup window cannot be read or updated
     */
    public int expireOverdue(Connection conn) throws SQLException {
        Integer saved = settings.getPickupWindowMinutes(conn);
        int window = saved == null ? DEFAULT_WINDOW_MINUTES : saved;
        LocalDateTime now = LocalDateTime.now(clock).truncatedTo(ChronoUnit.MINUTES);
        int expired = 0;
        try (PreparedStatement update = conn.prepareStatement(
                "UPDATE reservations SET status = 'EXPIRED' WHERE id = ? AND status = 'ACTIVE'")) {
            for (Reservation r : reservations.findAll(conn)) {
                if (r.getStatus() == ReservationStatus.ACTIVE && !now.isBefore(pickupDeadline(r, window))) {
                    update.setString(1, r.getId());
                    expired += update.executeUpdate();
                }
            }
        }
        return expired;
    }
}
