package equipmentReservation.controller;

import equipmentReservation.model.AuthorizationException;
import equipmentReservation.model.Equipment;
import equipmentReservation.model.NotFoundException;
import equipmentReservation.model.ReservationSystem;
import equipmentReservation.view.CatalogView;
import java.sql.SQLException;

/**
 * Handles the catalog's gestures: search, clear, opening the reservation
 * form and My Reservations, sign-out, and the administrator buttons
 * (FR-03 to FR-05).
 */
public class CatalogController extends AbstractController {

    /** Message for administrator screens that are not built yet. */
    static final String ADMIN_LATER = "This screen is coming with the administrator work (Track B).";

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
            case "clear" -> {
                view.clearFilters();
                search();
            }
            case "reserveSelected" -> reserveSelected(view);
            case "myReservations" -> navigator.showMyReservations();
            case "signOut" -> navigator.signOut();
            case "adminEquipment" -> navigator.showEquipmentManagement();
	    case "adminCheckout", "adminMaintenance", "adminSettings" ->
      	  	  view.showInfo(ADMIN_LATER);
            default -> throw new IllegalArgumentException("Unknown gesture: " + option);
        }
    }

    /** Runs the search with the current filters (FR-04, FR-05). */
    private void search() {
        CatalogView view = (CatalogView) getView();
        view.clearMessage();
        try {
            int total = system.searchCatalog("", null).size();
            view.showResults(system.searchCatalog(view.getNameQuery(), view.getSelectedCategory()), total);
        } catch (AuthorizationException e) {
            view.showError(e.getMessage());
        } catch (SQLException e) {
            view.showError("Could not load the catalog: " + e.getMessage());
        }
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
