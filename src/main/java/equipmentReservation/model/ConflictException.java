package equipmentReservation.model;
/** Indicates that the requested action conflicts with existing data (FR-21). */
public class ConflictException extends Exception {
    /**
     * Serialization version.
     */
    private static final long serialVersionUID = 1L;
    /**
     * Creates an exception for conflicting stored data.
     * @param message the explanation shown to the user
     */
    public ConflictException(String message) { super(message); }
}
