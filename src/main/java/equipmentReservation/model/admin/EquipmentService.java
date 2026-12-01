package equipmentReservation.model.admin;

import equipmentReservation.model.AbstractModel;
import equipmentReservation.model.AuthorizationException;
import equipmentReservation.model.Condition;
import equipmentReservation.model.Equipment;
import equipmentReservation.model.ModelEvent;
import equipmentReservation.model.NotFoundException;
import equipmentReservation.model.User;
import equipmentReservation.model.ValidationException;
import java.awt.event.ActionEvent;
import java.time.Clock;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;

/** Equipment management methods for signed-in users and administrators. */
public class EquipmentService extends AbstractModel {
    /**
     * Stores equipment and restoration history.
     */
    private final EquipmentAdminStore store;
    /**
     * Supplies the current account, or null when signed out.
     */
    private final Supplier<User> currentUser;
    /**
     * Supplies the restoration timestamp.
     */
    private final Clock clock;

    /**
     * Creates the equipment service.
     * @param store the equipment store
     * @param currentUser the current-account supplier
     * @param clock the source of the current time
     * @throws NullPointerException if any dependency is null
     */
    public EquipmentService(EquipmentAdminStore store, Supplier<User> currentUser, Clock clock) {
        this.store = Objects.requireNonNull(store);
        this.currentUser = Objects.requireNonNull(currentUser);
        this.clock = Objects.requireNonNull(clock);
    }

    /**
     * Checks that a user is signed in.
     * @return the current account
     * @throws AuthorizationException if signed out
     */
    private User requireSignIn() throws AuthorizationException {
        User user = currentUser.get();
        if (user == null) {
            throw new AuthorizationException("Sign in is required.");
        }
        return user;
    }

    /**
     * Checks administrator access (FR-20).
     * @return the current administrator
     * @throws AuthorizationException if the current account is absent or lacks administrator access
     */
    private User requireAdmin() throws AuthorizationException {
        User user = requireSignIn();
        if (!user.isAdmin()) {
            throw new AuthorizationException("Administrator access is required.");
        }
        return user;
    }

    /**
     * Validates and trims an equipment ID.
     * @param id the supplied equipment ID
     * @return the trimmed ID
     * @throws ValidationException if the ID is missing or blank
     */
    private String requireId(String id) throws ValidationException {
        if (id == null || id.isBlank()) {
            throw new ValidationException("Equipment ID is required.");
        }
        return id.trim();
    }

    /**
     * Validates item details before writing them.
     * @param equipment the submitted item
     * @return a validated copy
     * @throws ValidationException if the item or required details are invalid
     */
    private Equipment checkedEquipment(Equipment equipment) throws ValidationException {
        if (equipment == null) {
            throw new ValidationException("Equipment is required.");
        }
        return new Equipment(equipment.getId(), equipment.getName(), equipment.getCategory(),
                equipment.getDescription(), equipment.getCondition(), equipment.getOperationalStatus());
    }

    /**
     * Adds equipment as an administrator (FR-20, FR-21).
     * @param equipment the new item
     * @throws Exception if access is denied, details are invalid, the ID is duplicated, or the write fails
     */
    public void addEquipment(Equipment equipment) throws Exception {
        requireAdmin();
        store.insert(checkedEquipment(equipment));
        equipmentChanged();
    }

    /**
     * Updates equipment as an administrator and preserves its history (FR-20, FR-22).
     * @param equipment updated details with the existing ID
     * @throws Exception if access is denied, details or state are invalid, or the write fails
     */
    public void updateEquipment(Equipment equipment) throws Exception {
        requireAdmin();
        store.update(checkedEquipment(equipment));
        equipmentChanged();
    }

    /**
     * Finds equipment by ID for a signed-in user (FR-03).
     * @param id the equipment ID
     * @return the matching item
     * @throws Exception if access is denied, the ID is invalid or absent, or the read fails
     */
    public Equipment getEquipment(String id) throws Exception {
        requireSignIn();
        Equipment equipment = store.find(requireId(id));
        if (equipment == null) {
            throw new NotFoundException("Equipment " + id + " was not found.");
        }
        return equipment;
    }

    /**
     * Lists equipment for a signed-in user (FR-03).
     * @return the equipment available in the catalog
     * @throws Exception if access is denied or the read fails
     */
    public List<Equipment> listEquipment() throws Exception {
        requireSignIn();
        return List.copyOf(store.findAll());
    }

    /**
     * Lists catalog categories for a signed-in user (FR-03).
     * @return distinct categories sorted by name
     * @throws Exception if access is denied or the read fails
     */
    public List<String> listCategories() throws Exception {
        requireSignIn();
        return store.findAll().stream()
                .map(Equipment::getCategory)
                .distinct()
                .sorted()
                .toList();
    }

    /**
     * Restores equipment and records the administrator and time (FR-23).
     * @param id the equipment ID
     * @param condition the confirmed Good or Fair condition
     * @return the restored item
     * @throws Exception if access is denied, the request is invalid, or the restoration fails
     */
    public Equipment returnToService(String id, Condition condition) throws Exception {
        User admin = requireAdmin();
        String equipmentId = requireId(id);
        if (condition == null || condition == Condition.DAMAGED) {
            throw new ValidationException("Choose Good or Fair to return an item to service.");
        }
        Equipment updated = store.returnToService(equipmentId, condition,
                admin.getUsername(), clock.instant());
        equipmentChanged();
        return updated;
    }

    /**
     * Notifies listeners after an equipment change is saved.
     */
    private void equipmentChanged() {
        notifyChanged(new ModelEvent(this, ActionEvent.ACTION_PERFORMED, "EQUIPMENT"));
    }
}
