package equipmentReservation.model.admin;

import equipmentReservation.model.Condition;
import equipmentReservation.model.Equipment;
import java.time.Instant;
import java.util.List;

/** Stores equipment and its return-to-service history. */
public interface EquipmentAdminStore {
    /**
     * Looks up an equipment item (FR-03).
     * @param id the equipment ID
     * @return the item, or null when absent
     * @throws Exception if the item cannot be read
     */
    Equipment find(String id) throws Exception;

    /**
     * Reads all equipment (FR-03).
     * @return the equipment records
     * @throws Exception if the records cannot be read
     */
    List<Equipment> findAll() throws Exception;

    /**
     * Adds an item with a unique ID (FR-21).
     * @param equipment the item to insert
     * @throws Exception if the ID is already in use or the write fails
     */
    void insert(Equipment equipment) throws Exception;

    /**
     * Updates an existing item without changing its ID or history (FR-22).
     * @param equipment the replacement item details
     * @throws Exception if the item is missing, the transition is invalid, or the write fails
     */
    void update(Equipment equipment) throws Exception;

    /**
     * Restores a non-operational item and records who restored it and when (FR-23).
     * @param id the equipment ID
     * @param condition the confirmed Good or Fair condition
     * @param adminUsername the administrator account
     * @param time the instant of restoration
     * @return the restored equipment
     * @throws Exception if restoration is invalid or the write fails
     */
    Equipment returnToService(String id, Condition condition, String adminUsername, Instant time)
            throws Exception;
}
