package equipmentReservation.controller;

import equipmentReservation.model.AuthorizationException;
import equipmentReservation.model.Equipment;
import equipmentReservation.model.Reservation;
import equipmentReservation.model.ReservationSystem;
import equipmentReservation.model.Role;
import equipmentReservation.model.Session;
import equipmentReservation.model.admin.EquipmentService;
import equipmentReservation.model.persistence.Database;
import equipmentReservation.model.persistence.SqliteAdminStore;
import equipmentReservation.util.DateTimes;
import equipmentReservation.view.CatalogView;
import equipmentReservation.view.EquipmentManagementDialog;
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
import javax.swing.JOptionPane;

/** Opens the application's main screens and dialogs. */
public class AppNavigator {

    /** Tracks who is signed in. */
    private final Session session;

    /** Provides catalog and reservation operations. */
    private final ReservationSystem system;

    /** Provides administrator equipment operations. */
    private final EquipmentService equipmentService;

    /** Supplies the current time. */
    private final Clock clock;

    /** The main window currently shown. */
    private JFrame current;

    /**
     * Creates a navigator.
     *
     * @param session the active sign-in session
     * @param system the catalog and reservation model
     * @param clock the source of the current time
     * @param database the initialized application database
     */
    public AppNavigator(Session session, ReservationSystem system, Clock clock, Database database) {
        this.session = Objects.requireNonNull(session, "session");
        this.system = Objects.requireNonNull(system, "system");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.equipmentService = new EquipmentService(
                new SqliteAdminStore(database), session::getCurrentUser, clock);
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
        LoginController controller = new LoginController(this, session);
        LoginView view = new LoginView(session, controller);
        controller.setView(view);
        switchTo(view);
    }

    /** Shows the catalog, the home screen after sign-in (FR-03 to FR-05). */
    public void showCatalog() {
        CatalogController controller = new CatalogController(this, system);
        CatalogView view = new CatalogView(system, controller, session.getCurrentUser());
        controller.setView(view);
        controller.load();
        switchTo(view);
    }

    /** Opens equipment management for the signed-in administrator (FR-20 to FR-23). */
    public void showEquipmentManagement() {
        try {
            session.requireRole(Role.ADMIN);
        } catch (AuthorizationException e) {
            JOptionPane.showMessageDialog(
                    current, e.getMessage(), "Equipment Management", JOptionPane.ERROR_MESSAGE);
            return;
        }

        EquipmentManagementDialog dialog =
                new EquipmentManagementDialog(current, equipmentService);
        dialog.setModal(true);
        dialog.setLocationRelativeTo(current);
        dialog.setVisible(true);

        if (current instanceof CatalogView catalog
                && catalog.getController() instanceof CatalogController controller) {
            controller.load();
        }
    }

    /** Shows the signed-in borrower's reservations (FR-19). */
    public void showMyReservations() {
        MyReservationsController controller = new MyReservationsController(this, system);
        MyReservationsView view =
                new MyReservationsView(system, controller, session.getCurrentUser());
        controller.setView(view);
        controller.refresh();
        switchTo(view);
    }

    /**
     * Opens the reservation form for an item.
     *
     * @param item the item to reserve
     */
    public void openReserveDialog(Equipment item) {
        LocalDateTime start = LocalDateTime.now(clock).truncatedTo(ChronoUnit.HOURS).plusHours(1);
        ReserveController controller = new ReserveController(this, system);
        ReserveDialog dialog = new ReserveDialog(system, controller, item,
                DateTimes.format(start), DateTimes.format(start.plusHours(2)));
        controller.setView(dialog);

        JFrame owner = current;
        owner.setEnabled(false);
        dialog.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent event) {
                owner.setEnabled(true);
                owner.toFront();
            }
        });
        dialog.setLocationRelativeTo(owner);
        dialog.setVisible(true);
    }

    /**
     * Closes the reservation form and confirms the new reservation on the catalog.
     *
     * @param form the form to close
     * @param reservation the reservation that was created
     */
    public void reservationCreated(ReserveDialog form, Reservation reservation) {
        form.dispose();
        if (current instanceof CatalogView catalog) {
            catalog.showInfo("Reservation " + reservation.getId() + " created: "
                    + reservation.getItem().getId() + " " + reservation.getItem().getName()
                    + ", " + DateTimes.format(reservation.getStart())
                    + " to " + DateTimes.format(reservation.getEnd()) + ".");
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
     * Replaces the current main window and centers the new one.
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