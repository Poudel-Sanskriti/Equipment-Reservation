package equipmentReservation.model;

import equipmentReservation.model.admin.CirculationService;
import equipmentReservation.model.persistence.Database;
import equipmentReservation.model.persistence.EquipmentRepository;
import equipmentReservation.model.persistence.ReservationRepository;
import equipmentReservation.model.persistence.SqliteAdminStore;
import equipmentReservation.util.DateTimes;
import java.awt.event.ActionEvent;
import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Locale;
import java.util.Objects;
import java.util.TreeSet;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * The main model the controllers talk to: catalog search (FR-03 to FR-05),
 * creating reservations (FR-08, FR-09, FR-11, FR-13, FR-14) and the signed-in
 * borrower's reservations (FR-19). Every operation checks the session's role
 * first (NFR-08). Listeners are notified when a reservation is created.
 */
public class ReservationSystem extends AbstractModel {

    /** Longest allowed reservation, in days (FR-10). */
    public static final int MAX_DAYS = 7;

    /** Most active reservations one borrower may hold at once (FR-10). */
    public static final int MAX_ACTIVE = 3;

    /** How often the expiration timer runs, in seconds (FR-16). */
    public static final int TIMER_SECONDS = 60;


    /** Command sent to listeners after a reservation is created. */
    public static final String RESERVATION_ADDED = "reservationAdded";

    /** Event command fired when existing reservations change status, e.g. when they expire (FR-16). */
    public static final String RESERVATIONS_CHANGED = "reservationsChanged";

    /** Where all data is stored. */
    private final Database db;

    /** Who is signed in. */
    private final Session session;

    /** Loads equipment. */
    private final EquipmentRepository equipment;

    /** Loads and saves reservations. */
    private final ReservationRepository reservations;

    /** Expires reservations that were not picked up in time. */
    private final ExpirationService expiration;

    /** Runs {@link #expireOverdue()} every minute while the application is open. */
    private ScheduledExecutorService expirationTimer;

    /** Source of the current time; replaceable in tests. */
    private final Clock clock;

    /**
     * Creates the system using the computer's clock.
     *
     * @param db      the database
     * @param session who is signed in
     */
    public ReservationSystem(Database db, Session session) {
        this(db, session, Clock.systemDefaultZone());
    }

    /**
     * Creates the system with a given clock (used by tests).
     *
     * @param db      the database
     * @param session who is signed in
     * @param clock   source of the current time
     */
    public ReservationSystem(Database db, Session session, Clock clock) {
        this.db = Objects.requireNonNull(db, "db");
        this.session = Objects.requireNonNull(session, "session");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.equipment = new EquipmentRepository(db);
        this.reservations = new ReservationRepository(db);
        this.expiration = new ExpirationService(reservations, new SqliteAdminStore(db), this.clock);
    }

    /**
     * Returns the session this system checks roles against.
     *
     * @return the session
     */
    public Session getSession() {
        return session;
    }

    /**
     * Searches the catalog (FR-04, FR-05). The name match is case-insensitive
     * and partial; a blank name or a {@code null} category means "any".
     *
     * @param nameQuery part of the item name, or blank for all names
     * @param category  exact category, or {@code null} for all categories
     * @return matching items ordered by id; empty if none match
     * @throws AuthorizationException if nobody is signed in
     * @throws SQLException           if the catalog cannot be loaded
     */
    public List<Equipment> searchCatalog(String nameQuery, String category)
            throws AuthorizationException, SQLException {
        session.requireSignedIn();
        String needle = nameQuery == null ? "" : nameQuery.trim().toLowerCase(Locale.ROOT);
        List<Equipment> matches = new ArrayList<>();
        for (Equipment e : equipment.findAll()) {
            boolean nameOk = needle.isEmpty() || e.getName().toLowerCase(Locale.ROOT).contains(needle);
            boolean categoryOk = category == null || e.getCategory().equals(category);
            if (nameOk && categoryOk) {
                matches.add(e);
            }
        }
        return matches;
    }

    /**
     * Returns every category in the catalog, sorted, for the category filter (FR-05).
     *
     * @return the distinct categories
     * @throws AuthorizationException if nobody is signed in
     * @throws SQLException           if the catalog cannot be loaded
     */
    public List<String> getCategories() throws AuthorizationException, SQLException {
        session.requireSignedIn();
        TreeSet<String> categories = new TreeSet<>();
        for (Equipment e : equipment.findAll()) {
            categories.add(e.getCategory());
        }
        return new ArrayList<>(categories);
    }

    /**
     * Creates a reservation for the signed-in borrower (FR-08, FR-10, FR-11, FR-13).
     * The start may not be in the past, the period may be at most
     * {@value #MAX_DAYS} days, and a borrower may hold at most
     * {@value #MAX_ACTIVE} active reservations. The limit check, the overlap
     * check and the save run in one transaction, so two overlapping requests
     * cannot both be saved.
     *
     * @param equipmentId the item to reserve
     * @param start       start of the period
     * @param end         end of the period; must be after {@code start}
     * @return the new, active reservation
     * @throws AuthorizationException       if the signed-in user is not a borrower
     * @throws ValidationException          if start or end is missing, the start is in the past,
     *                                      end is not after start, the period is longer than
     *                                      {@value #MAX_DAYS} days, the item cannot be reserved (FR-09),
     *                                      or the borrower already has {@value #MAX_ACTIVE}
     *                                      active reservations (FR-10)
     * @throws NotFoundException            if the item does not exist
     * @throws ReservationConflictException if an active reservation for the item overlaps the period
     * @throws SQLException                 if the database operation fails
     */
    public Reservation reserve(String equipmentId, LocalDateTime start, LocalDateTime end)
            throws AuthorizationException, ValidationException, NotFoundException,
            ReservationConflictException, SQLException {
        session.requireRole(Role.BORROWER);
        if (start == null) {
            throw new ValidationException("Start time is required.");
        }
        if (end == null) {
            throw new ValidationException("End time is required.");
        }
        LocalDateTime now = LocalDateTime.now(clock).truncatedTo(ChronoUnit.MINUTES);
        if (start.isBefore(now)) {
            throw new ValidationException("Start time cannot be in the past.");
        }
        if (!end.isAfter(start)) {
            throw new ValidationException("End time must be later than the start time.");
        }
        if (end.isAfter(start.plusDays(MAX_DAYS))) {
            throw new ValidationException("A reservation can be at most " + MAX_DAYS + " days long.");
        }
        User borrower = session.getCurrentUser();
        Reservation[] created = new Reservation[1];
        int[] expired = new int[1];
        try {
            db.inTransaction(conn -> {
                expired[0] = expiration.expireOverdue(conn);
                Equipment item = equipment.findById(conn, equipmentId);
                String unavailable = unavailableReason(item);
                if (unavailable != null) {
                    throw new ValidationException(unavailable);
                }
                String restriction = CirculationService.equipmentRestriction(conn, item.getId());
                if (restriction != null) {
                    throw new ValidationException(item.getId() + " is " + restriction + " and cannot be reserved.");
                }
                long active = reservations.findByBorrower(conn, borrower.getUsername()).stream()
                        .filter(r -> r.getStatus() == ReservationStatus.ACTIVE).count();
                if (active >= MAX_ACTIVE) {
                    throw new ValidationException("You already have " + MAX_ACTIVE
                            + " active reservations (the maximum).");
                }
                for (Reservation other : reservations.findActiveByEquipment(conn, item.getId())) {
                    if (other.overlaps(start, end)) {
                        throw new ReservationConflictException(item.getId() + " is already reserved from "
                                + DateTimes.format(other.getStart()) + " to " + DateTimes.format(other.getEnd())
                                + ". Choose a time that does not overlap.");
                    }
                }
                created[0] = new Reservation(reservations.nextId(conn), borrower, item, start, end, now);
                reservations.save(conn, created[0]);
            });
        } catch (NotFoundException | ValidationException | ReservationConflictException | SQLException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
        if (expired[0] > 0) {
            notifyChanged(new ModelEvent(this, ActionEvent.ACTION_PERFORMED, RESERVATIONS_CHANGED));
        }
        notifyChanged(new ModelEvent(this, ActionEvent.ACTION_PERFORMED, RESERVATION_ADDED));
        return created[0];
    }

    /**
     * Loads live checkout and maintenance restrictions for the catalog.
     * @param items the equipment to check
     * @return current restrictions keyed by equipment ID
     * @throws SQLException if the restrictions cannot be read
     */
    public Map<String, String> getEquipmentRestrictions(List<Equipment> items) throws SQLException {
        Map<String, String> restrictions = new HashMap<>();
        try (var conn = db.getConnection()) {
            for (Equipment item : items) {
                String state = CirculationService.equipmentRestriction(conn, item.getId());
                if (state != null) {
                    restrictions.put(item.getId(), state);
                }
            }
        }
        return restrictions;
    }

    /**
     * Checks which items are available for a requested period (FR-06, FR-07).
     * Overdue reservations are expired first (FR-16). An item is unavailable if it
     * is non-operational, under maintenance, checked out, or has an active
     * reservation that overlaps the period; an end equal to another start is
     * not an overlap (FR-11).
     *
     * @param items the catalog items to check
     * @param start start of the requested period
     * @param end   end of the requested period; must be after {@code start}
     * @return the reason each unavailable item cannot be used, keyed by equipment ID;
     *         items not in the map are available
     * @throws AuthorizationException if nobody is signed in
     * @throws ValidationException    if start or end is missing, or end is not after start
     * @throws SQLException           if the records cannot be read
     */
    public Map<String, String> checkAvailability(List<Equipment> items, LocalDateTime start, LocalDateTime end)
            throws AuthorizationException, ValidationException, SQLException {
        session.requireSignedIn();
        if (start == null || end == null) {
            throw new ValidationException("Enter both a start and an end time to check availability.");
        }
        if (!end.isAfter(start)) {
            throw new ValidationException("End time must be later than the start time.");
        }
        expireOverdue();
        Map<String, String> unavailable = new HashMap<>();
        try (var conn = db.getConnection()) {
            for (Equipment item : items) {
                String reason = item.isOperational() ? CirculationService.equipmentRestriction(conn, item.getId())
                        : "non-operational";
                if (reason == null) {
                    for (Reservation other : reservations.findActiveByEquipment(conn, item.getId())) {
                        if (other.overlaps(start, end)) {
                            reason = "reserved from " + DateTimes.format(other.getStart())
                                    + " to " + DateTimes.format(other.getEnd());
                            break;
                        }
                    }
                }
                if (reason != null) {
                    unavailable.put(item.getId(), reason);
                }
            }
        }
        return unavailable;
    }

    /**
     * Tells why an item cannot be reserved, or {@code null} if it can (FR-09).
     * This is the one place the wording lives, so the screen and the model
     * give the same reason. Checkout and maintenance are checked separately
     * against current records.
     *
     * @param item the item
     * @return the reason, or {@code null} if the item can be reserved
     */
    public static String unavailableReason(Equipment item) {
        if (!item.isOperational()) {
            return item.getId() + " " + item.getName() + " is non-operational and cannot be reserved.";
        }
        return null;
    }

    /**
     * Returns the signed-in borrower's reservations, ordered by start (FR-19).
     *
     * @return the borrower's reservations; empty if there are none
     * @throws AuthorizationException if the signed-in user is not a borrower
     * @throws SQLException           if the reservations cannot be loaded
     */
    public List<Reservation> getMyReservations() throws AuthorizationException, SQLException {
        session.requireRole(Role.BORROWER);
        expireOverdue();
        return reservations.findByBorrower(session.getCurrentUser().getUsername());
    }

    /**
     * When a reservation's item was checked out and returned (FR-19).
     *
     * @param checkedOutAt when the item was handed to the borrower
     * @param returnedAt   when the item came back, or {@code null} if it is still out
     */
    public record CheckoutTimes(LocalDateTime checkedOutAt, LocalDateTime returnedAt) { }

    /**
     * Returns the checkout and return times of the signed-in borrower's
     * reservations, for the history (FR-19).
     *
     * @return the times keyed by reservation ID; reservations never checked out are absent
     * @throws AuthorizationException if the signed-in user is not a borrower
     * @throws SQLException           if the checkout records cannot be read
     */
    public Map<String, CheckoutTimes> getMyCheckoutTimes() throws AuthorizationException, SQLException {
        session.requireRole(Role.BORROWER);
        Map<String, CheckoutTimes> times = new HashMap<>();
        try (var conn = db.getConnection();
             var statement = conn.prepareStatement("""
                     SELECT c.reservation_id, c.checked_out_at, c.returned_at
                     FROM checkouts c JOIN reservations r ON r.id = c.reservation_id
                     WHERE r.borrower = ?
                     """)) {
            statement.setString(1, session.getCurrentUser().getUsername());
            try (var rows = statement.executeQuery()) {
                while (rows.next()) {
                    times.put(rows.getString(1),
                            new CheckoutTimes(time(rows.getString(2)), time(rows.getString(3))));
                }
            }
        }
        return times;
    }

    /**
     * Reads a stored time.
     *
     * @param text the stored text, or {@code null}
     * @return the time, or {@code null} if none is stored
     * @throws SQLException if the stored text is not a valid time
     */
    private static LocalDateTime time(String text) throws SQLException {
        if (text == null) {
            return null;
        }
        try {
            return DateTimes.parse(text);
        } catch (ValidationException e) {
            throw new SQLException("Invalid time in the database: " + text, e);
        }
    }

    /**
     * Cancels one of the signed-in borrower's active reservations (FR-18).
     * Overdue reservations are expired first, so a reservation whose pickup
     * time has passed can no longer be cancelled. The record is kept with the
     * status {@code CANCELLED} and its period becomes free again.
     *
     * @param id the reservation to cancel
     * @throws AuthorizationException    if the signed-in user is not a borrower, or the
     *                                   reservation belongs to another borrower
     * @throws NotFoundException         if no reservation has this id
     * @throws InvalidOperationException if the reservation is not active
     * @throws SQLException              if the database operation fails
     */
    public void cancel(String id) throws AuthorizationException, NotFoundException,
            InvalidOperationException, SQLException {
        session.requireRole(Role.BORROWER);
        String me = session.getCurrentUser().getUsername();
        try {
            db.inTransaction(conn -> {
                expiration.expireOverdue(conn);
                Reservation r = reservations.findById(conn, id);
                if (!r.getBorrower().getUsername().equals(me)) {
                    throw new AuthorizationException("You can only cancel your own reservations.");
                }
                if (r.getStatus() != ReservationStatus.ACTIVE) {
                    throw new InvalidOperationException("Only active reservations can be cancelled (this one is "
                            + statusText(r.getStatus()) + ").");
                }
                try (var update = conn.prepareStatement(
                        "UPDATE reservations SET status = 'CANCELLED' WHERE id = ? AND status = 'ACTIVE'")) {
                    update.setString(1, id);
                    update.executeUpdate();
                }
            });
        } catch (AuthorizationException | NotFoundException | InvalidOperationException | SQLException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
        notifyChanged(new ModelEvent(this, ActionEvent.ACTION_PERFORMED, RESERVATIONS_CHANGED));
    }

    /**
     * Returns the saved pickup window, so screens can show each reservation's
     * pickup deadline (FR-15).
     *
     * @return the pickup window in minutes ({@value ExpirationService#DEFAULT_WINDOW_MINUTES} if none is saved)
     * @throws SQLException if the setting cannot be read
     */
    public int getPickupWindowMinutes() throws SQLException {
        try (var conn = db.getConnection()) {
            Integer saved = new SqliteAdminStore(db).getPickupWindowMinutes(conn);
            return saved == null ? ExpirationService.DEFAULT_WINDOW_MINUTES : saved;
        }
    }

    /**
     * Turns a status into words for messages, e.g. "Checked out".
     *
     * @param status the status
     * @return the status in words
     */
    private static String statusText(ReservationStatus status) {
        String words = status.name().replace('_', ' ').toLowerCase(Locale.ROOT);
        return Character.toUpperCase(words.charAt(0)) + words.substring(1);
    }

    /**
     * Expires every reservation whose pickup deadline has passed (FR-16, FR-38)
     * and tells the screens if anything changed. Runs at startup, before
     * reserving and listing reservations, and every minute on a timer.
     *
     * @return how many reservations were expired
     * @throws SQLException if the database operation fails
     */
    public int expireOverdue() throws SQLException {
        int[] expired = new int[1];
        db.<RuntimeException>inTransaction(conn -> expired[0] = expiration.expireOverdue(conn));
        if (expired[0] > 0) {
            notifyChanged(new ModelEvent(this, ActionEvent.ACTION_PERFORMED, RESERVATIONS_CHANGED));
        }
        return expired[0];
    }

    /**
     * Starts checking for expired reservations every minute on a background
     * daemon thread (FR-16). A failed check is reported and the timer keeps
     * running. Calling it again while running does nothing.
     */
    public synchronized void startExpirationTimer() {
        if (expirationTimer != null) {
            return;
        }
        expirationTimer = Executors.newSingleThreadScheduledExecutor(task -> {
            Thread thread = new Thread(task, "expiration");
            thread.setDaemon(true);
            return thread;
        });
        expirationTimer.scheduleAtFixedRate(() -> {
            try {
                expireOverdue();
            } catch (Exception e) {
                System.err.println("Expiration check failed: " + e.getMessage());
            }
        }, TIMER_SECONDS, TIMER_SECONDS, TimeUnit.SECONDS);
    }

    /**
     * Stops the expiration timer. Safe to call when it is not running.
     */
    public synchronized void stopExpirationTimer() {
        if (expirationTimer != null) {
            expirationTimer.shutdownNow();
            expirationTimer = null;
        }
    }
}
