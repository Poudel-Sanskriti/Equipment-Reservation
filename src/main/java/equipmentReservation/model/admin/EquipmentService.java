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
    private final EquipmentAdminStore store;
    private final Supplier<User> currentUser;
    private final Clock clock;

    public EquipmentService(EquipmentAdminStore store, Supplier<User> currentUser, Clock clock) {
        this.store = Objects.requireNonNull(store);
        this.currentUser = Objects.requireNonNull(currentUser);
        this.clock = Objects.requireNonNull(clock);
    }

    private User requireSignIn() throws AuthorizationException {
        User user = currentUser.get();
        if (user == null) {
            throw new AuthorizationException("Sign in is required.");
        }
        return user;
    }

    private User requireAdmin() throws AuthorizationException {
        User user = requireSignIn();
        if (!user.isAdmin()) {
            throw new AuthorizationException("Administrator access is required.");
        }
        return user;
    }

    private String requireId(String id) throws ValidationException {
        if (id == null || id.isBlank()) {
            throw new ValidationException("Equipment ID is required.");
        }
        return id.trim();
    }

    private Equipment checkedEquipment(Equipment equipment) throws ValidationException {
        if (equipment == null) {
            throw new ValidationException("Equipment is required.");
        }
        return new Equipment(equipment.getId(), equipment.getName(), equipment.getCategory(),
                equipment.getDescription(), equipment.getCondition(), equipment.getOperationalStatus());
    }

    /** FR-20, FR-21: Administrators can add valid equipment with unique IDs. */
    public void addEquipment(Equipment equipment) throws Exception {
        requireAdmin();
        store.insert(checkedEquipment(equipment));
        equipmentChanged();
    }

    /** FR-22: Equipment can be edited without changing its ID or reservation history. */
    public void updateEquipment(Equipment equipment) throws Exception {
        requireAdmin();
        store.update(checkedEquipment(equipment));
        equipmentChanged();
    }

    /** FR-03: Signed-in users can look up equipment by ID. */
    public Equipment getEquipment(String id) throws Exception {
        requireSignIn();
        Equipment equipment = store.find(requireId(id));
        if (equipment == null) {
            throw new NotFoundException("Equipment " + id + " was not found.");
        }
        return equipment;
    }

    /** FR-03: Signed-in users can view the equipment catalog. */
    public List<Equipment> listEquipment() throws Exception {
        requireSignIn();
        return List.copyOf(store.findAll());
    }

    /** FR-03: Returns the available category names in alphabetical order. */
    public List<String> listCategories() throws Exception {
        requireSignIn();
        return store.findAll().stream()
                .map(Equipment::getCategory)
                .distinct()
                .sorted()
                .toList();
    }

    /** FR-23: Return a non-operational item to service and record the administrator. */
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

    private void equipmentChanged() {
        notifyChanged(new ModelEvent(this, ActionEvent.ACTION_PERFORMED, "EQUIPMENT"));
    }
}
