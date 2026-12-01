package equipmentReservation.model.admin;

/** Reads and saves the reservation pickup window. */
public interface SettingsStore {
    /**
     * Reads the saved pickup window (FR-15).
     * @return the configured minutes, or null if unset
     * @throws Exception if the setting cannot be read
     */
    Integer getPickupWindowMinutes() throws Exception;

    /**
     * Saves the pickup window (FR-15).
     * @param minutes the duration in minutes
     * @throws Exception if the setting cannot be saved
     */
    void setPickupWindowMinutes(int minutes) throws Exception;
}
