package equipmentReservation;

import equipmentReservation.controller.AppNavigator;
import equipmentReservation.model.ReservationSystem;
import equipmentReservation.model.Session;
import equipmentReservation.model.persistence.Database;
import equipmentReservation.model.persistence.SampleDataSeeder;
import equipmentReservation.model.persistence.UserRepository;
import equipmentReservation.view.Theme;
import java.sql.SQLException;
import java.time.Clock;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;

/**
 * Starts the Equipment Reservation and Checkout System: opens (or creates)
 * the local SQLite database, adds the sample data on first run, and shows the
 * sign-in screen.
 */
public final class Main {

    /** Database file used when no path is given. */
    static final String DEFAULT_DB = "equipment-reservation.db";

    /** Not instantiable. */
    private Main() {
    }

    /**
     * Runs the application.
     *
     * @param args optional: the path of the database file
     *             (default {@value #DEFAULT_DB} in the current folder)
     */
    public static void main(String[] args) {
        String path = args.length > 0 ? args[0] : DEFAULT_DB;
        Database db = new Database(path);
        try {
            db.createSchema();
            new SampleDataSeeder(db).seedIfEmpty();
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(null, "Could not open the database " + path + ":\n"
                    + e.getMessage(), "Equipment Reservation System", JOptionPane.ERROR_MESSAGE);
            System.exit(1);
            return;
        }

        Session session = new Session(new UserRepository(db));
        ReservationSystem system = new ReservationSystem(db, session);
        try {
            system.expireOverdue(); // startup sweep (FR-38)
        } catch (SQLException e) {
            System.err.println("Expiration check failed: " + e.getMessage());
        }
        system.startExpirationTimer();
        SwingUtilities.invokeLater(() -> {
            Theme.install();
            new AppNavigator(session, system, Clock.systemDefaultZone(), db).showLogin();
        });
    }
}
