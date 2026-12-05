package equipmentReservation.controller;

import equipmentReservation.model.AuthorizationException;
import equipmentReservation.model.InvalidOperationException;
import equipmentReservation.model.NotFoundException;
import equipmentReservation.model.Reservation;
import equipmentReservation.model.ReservationSystem;
import equipmentReservation.view.MyReservationsView;
import java.sql.SQLException;

/**
 * Handles My Reservations' gestures: refresh, cancel, back to the catalog
 * and sign-out (FR-18, FR-19).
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
            view.showReservations(system.getMyReservations(), system.getPickupWindowMinutes(),
                    system.getMyCheckoutTimes());
        } catch (AuthorizationException e) {
            view.showError(e.getMessage());
        } catch (SQLException e) {
            view.showError("Could not load your reservations: " + e.getMessage());
        }
    }

    /**
     * Cancels the reservation selected on the Active tab after the borrower
     * confirms (FR-18). Refusals are shown in the red message box.
     */
    public void cancelSelected() {
        MyReservationsView view = (MyReservationsView) getView();
        Reservation selected = view.getSelectedActiveReservation();
        if (selected == null) {
            view.showError("Select a reservation first.");
            return;
        }
        if (!view.confirmCancel(selected)) {
            return;
        }
        try {
            system.cancel(selected.getId());
            view.showInfo(selected.getId() + " cancelled.");
        } catch (AuthorizationException | NotFoundException | InvalidOperationException e) {
            view.showError(e.getMessage());
        } catch (SQLException e) {
            view.showError("Could not cancel the reservation: " + e.getMessage());
        }
    }

    /**
     * Handles a gesture from My Reservations.
     *
     * @param option "refresh", "cancel", "backToCatalog" or "signOut"
     */
    @Override
    public void operation(String option) {
        switch (option) {
            case "refresh" -> refresh();
            case "cancel" -> cancelSelected();
            case "backToCatalog" -> navigator.showCatalog();
            case "signOut" -> navigator.signOut();
            default -> throw new IllegalArgumentException("Unknown gesture: " + option);
        }
    }
}
