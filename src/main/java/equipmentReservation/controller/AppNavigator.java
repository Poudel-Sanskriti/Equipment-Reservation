package equipmentReservation.controller;

import equipmentReservation.model.Equipment;
import equipmentReservation.model.Reservation;
import equipmentReservation.model.ReservationSystem;
import equipmentReservation.model.Session;
import equipmentReservation.util.DateTimes;
import equipmentReservation.view.CatalogView;
import equipmentReservation.view.LoginView;
import equipmentReservation.view.MyReservationsView;
import equipmentReservation.view.ReserveDialog;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Objects;
import javax.swing.JFrame;

/**
 * Opens the screens and moves between them, so that one main window is open
 * at a time (sign-in, catalog, my reservations) plus the reservation form.
 * Each screen is created with its own controller (one controller per view).
 */
public class AppNavigator {

    /** Who is signed in. */
    private final Session session;

    /** The main model. */
    private final ReservationSystem system;

    /** Used to suggest a start time in the reservation form. */
    private final Clock clock;

    /** The main window currently shown. */
    private JFrame current;

    /**
     * Creates a navigator.
     *
     * @param session who is signed in
     * @param system  the main model
     * @param clock   source of the current time
     */
    public AppNavigator(Session session, ReservationSystem system, Clock clock) {
        this.session = Objects.requireNonNull(session, "session");
        this.system = Objects.requireNonNull(system, "system");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    /**
     * Returns the main window currently shown.
     *
     * @return the current window, or {@code null} before the first screen opens
     */
    public JFrame getCurrent() {
        return current;
    }

    /** Shows the sign-in screen (FR-01). */
    public void showLogin() {
        LoginController c = new LoginController(this, session);
        LoginView v = new LoginView(session, c);
        c.setView(v);
        switchTo(v);
    }

    /** Shows the catalog, the home screen after sign-in (FR-03 to FR-05). */
    public void showCatalog() {
        CatalogController c = new CatalogController(this, system);
        CatalogView v = new CatalogView(system, c, session.getCurrentUser());
        c.setView(v);
        c.load();
        switchTo(v);
    }

    /** Shows the signed-in borrower's reservations (FR-19). */
    public void showMyReservations() {
        MyReservationsController c = new MyReservationsController(this, system);
        MyReservationsView v = new MyReservationsView(system, c, session.getCurrentUser());
        c.setView(v);
        c.refresh();
        switchTo(v);
    }

    /**
     * Opens the reservation form for one item over the current window. The
     * window behind it is disabled until the form closes.
     *
     * @param item the item to reserve
     */
    public void openReserveDialog(Equipment item) {
        LocalDateTime start = LocalDateTime.now(clock).truncatedTo(ChronoUnit.HOURS).plusHours(1);
        ReserveController c = new ReserveController(this, system);
        ReserveDialog d = new ReserveDialog(system, c, item,
                DateTimes.format(start), DateTimes.format(start.plusHours(2)));
        c.setView(d);
        JFrame owner = current;
        owner.setEnabled(false);
        d.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                owner.setEnabled(true);
                owner.toFront();
            }
        });
        d.setLocationRelativeTo(owner);
        d.setVisible(true);
    }

    /**
     * Closes the reservation form and confirms the new reservation on the catalog.
     *
     * @param form the form to close
     * @param r    the reservation that was created
     */
    public void reservationCreated(ReserveDialog form, Reservation r) {
        form.dispose();
        if (current instanceof CatalogView catalog) {
            catalog.showInfo("Reservation " + r.getId() + " created: " + r.getItem().getId() + " "
                    + r.getItem().getName() + ", " + DateTimes.format(r.getStart()) + " to "
                    + DateTimes.format(r.getEnd()) + ".");
        }
    }

    /** Signs the user out and returns to the sign-in screen (FR-02). */
    public void signOut() {
        session.signOut();
        showLogin();
    }

    /** Closes the application. */
    public void exit() {
        if (current != null) {
            current.dispose();
        }
        System.exit(0);
    }

    /**
     * Replaces the current main window with another, centred on screen.
     *
     * @param next the window to show
     */
    private void switchTo(JFrame next) {
        if (current != null) {
            current.dispose();
        }
        current = next;
        next.setLocationRelativeTo(null);
        next.setVisible(true);
    }
}
