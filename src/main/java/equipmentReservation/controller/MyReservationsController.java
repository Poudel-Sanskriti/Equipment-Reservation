package equipmentReservation.controller;

import equipmentReservation.model.AuthorizationException;
import equipmentReservation.model.ReservationSystem;
import equipmentReservation.view.MyReservationsView;
import java.sql.SQLException;

/**
 * Handles My Reservations' gestures: refresh, back to the catalog and
 * sign-out (FR-19).
 */
public class MyReservationsController extends AbstractController {

    /** Opens other screens. */
    private final AppNavigator navigator;

    /** The main model. */
    private final ReservationSystem system;

    /**
     * Creates the controller.
     *
     * @param navigator opens other screens
     * @param system    the main model
     */
    public MyReservationsController(AppNavigator navigator, ReservationSystem system) {
        this.navigator = navigator;
        this.system = system;
        setModel(system);
    }

    /** Reloads the signed-in borrower's reservations. */
    public void refresh() {
        MyReservationsView view = (MyReservationsView) getView();
        try {
            view.showReservations(system.getMyReservations());
        } catch (AuthorizationException e) {
            view.showError(e.getMessage());
        } catch (SQLException e) {
            view.showError("Could not load your reservations: " + e.getMessage());
        }
    }

    /**
     * Handles a gesture from My Reservations.
     *
     * @param option "refresh", "backToCatalog" or "signOut"
     */
    @Override
    public void operation(String option) {
        switch (option) {
            case "refresh" -> refresh();
            case "backToCatalog" -> navigator.showCatalog();
            case "signOut" -> navigator.signOut();
            default -> throw new IllegalArgumentException("Unknown gesture: " + option);
        }
    }
}
