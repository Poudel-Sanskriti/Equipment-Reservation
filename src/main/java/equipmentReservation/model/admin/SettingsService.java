package equipmentReservation.model.admin;

import equipmentReservation.model.AbstractModel;
import equipmentReservation.model.AuthorizationException;
import equipmentReservation.model.ModelEvent;
import equipmentReservation.model.User;
import equipmentReservation.model.ValidationException;
import java.awt.event.ActionEvent;
import java.util.Objects;
import java.util.function.Supplier;

/** Administrator settings for reservation pickups. */
public class SettingsService extends AbstractModel {
    /**
     * Reads and writes the pickup window.
     */
    private final SettingsStore store;
    /**
     * Supplies the current account, or null when signed out.
     */
    private final Supplier<User> currentUser;

    /**
     * Creates the pickup settings service.
     * @param store the settings store
     * @param currentUser the current-account supplier
     * @throws NullPointerException if either dependency is null
     */
    public SettingsService(SettingsStore store, Supplier<User> currentUser) {
        this.store = Objects.requireNonNull(store);
        this.currentUser = Objects.requireNonNull(currentUser);
    }

    /**
     * Reads the pickup window for a signed-in user (FR-15).
     * @return the stored duration in minutes, or 30 if unset
     * @throws Exception if access is denied or the setting cannot be read
     */
    public int getPickupWindowMinutes() throws Exception {
        requireSignIn();
        Integer saved = store.getPickupWindowMinutes();
        return saved == null ? 30 : saved;
    }

    /**
     * Changes the pickup window as an administrator (FR-15).
     * @param minutes the new duration, from 1 through 1440
     * @throws Exception if access is denied, the duration is invalid, or the setting cannot be saved
     */
    public void setPickupWindowMinutes(int minutes) throws Exception {
        User user = requireSignIn();
        if (!user.isAdmin()) {
            throw new AuthorizationException("Administrator access is required.");
        }
        if (minutes < 1 || minutes > 1440) {
            throw new ValidationException("Pickup window must be between 1 and 1440 minutes.");
        }
        store.setPickupWindowMinutes(minutes);
        notifyChanged(new ModelEvent(this, ActionEvent.ACTION_PERFORMED, "SETTINGS"));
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
}
