package equipmentReservation.controller;

import equipmentReservation.model.AuthorizationException;
import equipmentReservation.model.Equipment;
import equipmentReservation.model.NotFoundException;
import equipmentReservation.model.ReservationSystem;
import equipmentReservation.model.ValidationException;
import equipmentReservation.util.DateTimes;
import equipmentReservation.view.CatalogView;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.Map;

/**
 * Handles the catalog's gestures: search, clear, opening the reservation
 * form and My Reservations, sign-out, and the administrator buttons
 * (FR-03 to FR-07).
 */
public class CatalogController extends AbstractController {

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
    public CatalogController(AppNavigator navigator, ReservationSystem system) {
        this.navigator = navigator;
        this.system = system;
        setModel(system);
    }

    /**
     * Fills the category filter and shows the whole catalog.
     */
    public void load() {
        CatalogView view = (CatalogView) getView();
        try {
            view.setCategories(system.getCategories());
        } catch (AuthorizationException | SQLException e) {
            view.showError(e.getMessage());
        }
        search();
    }

    /**
     * Handles a gesture from the catalog.
     *
     * @param option the gesture name
     */
    @Override
    public void operation(String option) {
        CatalogView view = (CatalogView) getView();
        switch (option) {
            case "search" -> search();
            case "refresh" -> refresh();
            case "clear" -> {
                view.clearFilters();
                search();
            }
            case "reserveSelected" -> reserveSelected(view);
            case "myReservations" -> navigator.showMyReservations();
            case "signOut" -> navigator.signOut();
            case "adminEquipment" -> navigator.showEquipmentManagement();

            case "adminCheckout" -> navigator.showCirculation(false);
            case "adminMaintenance" -> navigator.showCirculation(true);
            case "adminSettings" -> navigator.showSettings();
            default -> throw new IllegalArgumentException("Unknown gesture: " + option);
        }
    }

    /**
     * Shows the items matching the filters. When a period is entered, also
     * shows whether each item is available for it (FR-06, FR-07); a missing or
     * invalid time is reported and the period is ignored.
     */
    private void search() {
        ((CatalogView) getView()).clearMessage();
        refresh();
    }

    /**
     * Reloads the table with the current filters without clearing the message,
     * for example after another window adds or cancels a reservation.
     */
    private void refresh() {
        CatalogView view = (CatalogView) getView();
        try {
            int total = system.searchCatalog("", null).size();
            var items = system.searchCatalog(view.getNameQuery(), view.getSelectedCategory());
            Map<String, String> restrictions = system.getEquipmentRestrictions(items);
            Map<String, String> unavailable = null;
            if (!view.getPeriodStart().isEmpty() || !view.getPeriodEnd().isEmpty()) {
                try {
                    unavailable = system.checkAvailability(items,
                            time(view.getPeriodStart()), time(view.getPeriodEnd()));
                } catch (ValidationException e) {
                    view.showResults(items, total, restrictions);
                    view.showError(e.getMessage());
                    return;
                }
            }
            view.showResults(items, total, restrictions, unavailable);
        } catch (AuthorizationException e) {
            view.showError(e.getMessage());
        } catch (SQLException e) {
            view.showError("Could not load the catalog: " + e.getMessage());
        }
    }

    /**
     * Parses a typed time.
     *
     * @param text the typed text
     * @return the time, or {@code null} if the text is blank
     * @throws ValidationException if the text is not in the expected format
     */
    private static LocalDateTime time(String text) throws ValidationException {
        return text.isEmpty() ? null : DateTimes.parse(text);
    }

    /**
     * Opens the reservation form for the selected item.
     *
     * @param view the catalog
     */
    private void reserveSelected(CatalogView view) {
        String id = view.getSelectedEquipmentId();
        if (id == null) {
            view.showError("Select an item in the table first.");
            return;
        }
        try {
            Equipment item = system.searchCatalog("", null).stream()
                    .filter(e -> e.getId().equals(id)).findFirst()
                    .orElseThrow(() -> new NotFoundException("Item " + id + " no longer exists."));
            String unavailable = ReservationSystem.unavailableReason(item);
            if (unavailable != null) {
                view.showError(unavailable);
                return;
            }
            view.clearMessage();
            navigator.openReserveDialog(item);
        } catch (AuthorizationException | NotFoundException e) {
            view.showError(e.getMessage());
        } catch (SQLException e) {
            view.showError("Could not load the item: " + e.getMessage());
        }
    }
}
