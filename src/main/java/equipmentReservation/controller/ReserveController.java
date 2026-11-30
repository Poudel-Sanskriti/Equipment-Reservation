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
import java.time.Duration;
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
            case "plus1h" -> quickEnd(view, Duration.ofHours(1));
            case "plus2h" -> quickEnd(view, Duration.ofHours(2));
            case "plus4h" -> quickEnd(view, Duration.ofHours(4));
            case "plus1d" -> quickEnd(view, Duration.ofDays(1));
            case "resetEnd" -> resetEnd(view);
            default -> throw new IllegalArgumentException("Unknown gesture: " + option);
        }
    }

    /**
     * Works out the start plus a duration, in the {@value DateTimes#PATTERN}
     * format (FR-39). Used by the Reset button.
     *
     * @param startText the text in the Start field
     * @param duration  how long the reservation should last
     * @return the end time as text
     * @throws ValidationException if the start is not a valid date and time (NFR-04)
     */
    public static String endAfter(String startText, Duration duration) throws ValidationException {
        return DateTimes.format(DateTimes.parse(startText).plus(duration));
    }

    /**
     * Works out the new end time when a quick-duration button is clicked: the
     * current End plus the duration, so repeated clicks add up. If the End is
     * empty, invalid or not after the Start, the duration is added to the
     * Start instead.
     *
     * @param startText the text in the Start field
     * @param endText   the text in the End field
     * @param duration  how much time to add
     * @return the new end time as text
     * @throws ValidationException if the start is not a valid date and time (NFR-04)
     */
    public static String extendEnd(String startText, String endText, Duration duration)
            throws ValidationException {
        LocalDateTime start = DateTimes.parse(startText);
        LocalDateTime base = start;
        try {
            LocalDateTime end = DateTimes.parse(endText);
            if (end.isAfter(start)) {
                base = end;
            }
        } catch (ValidationException e) {
            // an empty or invalid End counts from the Start
        }
        return DateTimes.format(base.plus(duration));
    }

    /**
     * Adds a duration to the End field, or marks the Start field if it is not
     * a valid time.
     *
     * @param view     the reservation form
     * @param duration how much time to add
     */
    private void quickEnd(ReserveDialog view, Duration duration) {
        try {
            view.setEndText(extendEnd(view.getStartText(), view.getEndText(), duration));
            view.clearError();
        } catch (ValidationException e) {
            view.showFieldError("start", "Start: " + e.getMessage());
        }
    }

    /**
     * Sets the End field back to the default: Start + 2 hours.
     *
     * @param view the reservation form
     */
    private void resetEnd(ReserveDialog view) {
        try {
            view.setEndText(endAfter(view.getStartText(), Duration.ofHours(2)));
            view.clearError();
        } catch (ValidationException e) {
            view.showFieldError("start", "Start: " + e.getMessage());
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
            if (end.isAfter(start)) {
                view.showError(e.getMessage());
            } else {
                view.showFieldError("end", e.getMessage());
            }
        } catch (ReservationConflictException | NotFoundException | AuthorizationException e) {
            view.showError(e.getMessage());
        } catch (SQLException e) {
            view.showError("Could not save the reservation: " + e.getMessage());
        }
    }
}
