package equipmentReservation.model;
/** Indicates an operation is prohibited by the item's current state (FR-23). */
public class InvalidOperationException extends Exception {
    /**
     * Serialization version.
     */
    private static final long serialVersionUID = 1L;
    /**
     * Creates an exception for an operation rejected in the current state.
     * @param message the explanation shown to the user
     */
    public InvalidOperationException(String message) { super(message); }
}
