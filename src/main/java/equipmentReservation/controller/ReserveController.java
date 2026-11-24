package equipmentReservation.controller;

import equipmentReservation.model.AuthorizationException;
import equipmentReservation.model.NotFoundException;
import equipmentReservation.model.Reservation;
import equipmentReservation.model.ReservationConflictException;
import equipmentReservation.model.ReservationSystem;
import equipmentReservation.model.ValidationException;
import equipmentReservation.util.DateTimes;
import equipmentReservation.view.ReserveDialog;
import java.sql.SQLException;
import java.time.LocalDateTime;

/**
 * Handles the reservation form's gestures: "confirm" and "cancel"
 * (FR-08, FR-11, FR-13, FR-14).
 */
public class ReserveController extends AbstractController {

    /** Closes the form and confirms the reservation. */
    private final AppNavigator navigator;

    /** The main model. */
    private final ReservationSystem system;

    /**
     * Creates the controller.
     *
     * @param navigator closes the form after a reservation
     * @param system    the main model
     */
    public ReserveController(AppNavigator navigator, ReservationSystem system) {
        this.navigator = navigator;
        this.system = system;
        setModel(system);
    }

    /**
     * Handles a gesture from the reservation form.
     *
     * @param option "confirm" or "cancel"
     */
    @Override
    public void operation(String option) {
        ReserveDialog view = (ReserveDialog) getView();
        switch (option) {
            case "confirm" -> confirm(view);
            case "cancel" -> view.dispose();
            default -> throw new IllegalArgumentException("Unknown gesture: " + option);
        }
    }

    /**
     * Reads the form, asks the model to reserve, and shows the reason if it is
     * rejected (FR-14). The typed values are kept when there is an error (NFR-04).
     *
     * @param view the reservation form
     */
    private void confirm(ReserveDialog view) {
        LocalDateTime start;
        LocalDateTime end;
        try {
            start = DateTimes.parse(view.getStartText());
        } catch (ValidationException e) {
            view.showFieldError("start", "Start: " + e.getMessage());
            return;
        }
        try {
            end = DateTimes.parse(view.getEndText());
        } catch (ValidationException e) {
            view.showFieldError("end", "End: " + e.getMessage());
            return;
        }
        try {
            Reservation r = system.reserve(view.getItem().getId(), start, end);
            navigator.reservationCreated(view, r);
        } catch (ValidationException e) {
            view.showFieldError("end", e.getMessage());
        } catch (ReservationConflictException | NotFoundException | AuthorizationException e) {
            view.showError(e.getMessage());
        } catch (SQLException e) {
            view.showError("Could not save the reservation: " + e.getMessage());
        }
    }
}
