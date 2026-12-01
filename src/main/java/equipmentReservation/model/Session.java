package equipmentReservation.model;

import equipmentReservation.model.persistence.UserRepository;
import equipmentReservation.util.PasswordHasher;
import java.awt.event.ActionEvent;
import java.sql.SQLException;
import java.util.Objects;

/**
 * Who is signed in, and what they are allowed to do (FR-01, FR-02, NFR-08).
 *
 * <p>The role always comes from the stored account; the user cannot choose
 * it. Model operations call {@link #requireRole(Role)} before doing anything
 * role-specific, so permissions are enforced in the model and not only by
 * hiding buttons in the GUI. Listeners are notified when a user signs in or
 * out.</p>
 */
public class Session extends AbstractModel {

    /** Message for every failed sign-in; it does not reveal which part was wrong. */
    public static final String INVALID_CREDENTIALS = "Invalid username or password.";

    /** Command sent to listeners after a successful sign-in. */
    public static final String SIGNED_IN = "signedIn";

    /** Command sent to listeners after a sign-out. */
    public static final String SIGNED_OUT = "signedOut";

    /** Where user accounts are loaded from. */
    private final UserRepository users;

    /** The signed-in user, or {@code null} when signed out (association R3). */
    private User currentUser;

    /**
     * Creates a signed-out session.
     *
     * @param users where user accounts are loaded from; not null
     */
    public Session(UserRepository users) {
        this.users = Objects.requireNonNull(users, "users");
    }

    /**
     * Signs a user in by checking the password against the stored salted
     * hash (FR-01, NFR-08). On success the user becomes current and listeners
     * are notified; on failure the session stays as it was.
     *
     * @param username the username typed by the user
     * @param password the password typed by the user
     * @return the signed-in user
     * @throws ValidationException    if the username or password is blank (NFR-04)
     * @throws AuthorizationException if the username does not exist or the
     *                                password is wrong; the message is the same
     *                                for both ({@value #INVALID_CREDENTIALS})
     * @throws SQLException           if the account cannot be loaded
     */
    public User signIn(String username, String password)
            throws ValidationException, AuthorizationException, SQLException {
        if (username == null || username.isBlank()) {
            throw new ValidationException("Username is required.");
        }
        if (password == null || password.isEmpty()) {
            throw new ValidationException("Password is required.");
        }
        User user;
        try {
            user = users.findByUsername(username.trim());
        } catch (NotFoundException e) {
            throw new AuthorizationException(INVALID_CREDENTIALS);
        }
        if (!PasswordHasher.verify(password, user.getSalt(), user.getPasswordHash())) {
            throw new AuthorizationException(INVALID_CREDENTIALS);
        }
        currentUser = user;
        notifyChanged(new ModelEvent(this, ActionEvent.ACTION_PERFORMED, SIGNED_IN));
        return user;
    }

    /**
     * Signs the current user out and notifies listeners. Afterwards no
     * role-specific operation is allowed until someone signs in again (FR-02).
     */
    public void signOut() {
        currentUser = null;
        notifyChanged(new ModelEvent(this, ActionEvent.ACTION_PERFORMED, SIGNED_OUT));
    }

    /**
     * Returns the signed-in user.
     *
     * @return the current user, or {@code null} if nobody is signed in
     */
    public User getCurrentUser() {
        return currentUser;
    }

    /**
     * Tells whether someone is signed in.
     *
     * @return {@code true} if a user is signed in
     */
    public boolean isSignedIn() {
        return currentUser != null;
    }

    /**
     * Checks that someone is signed in, whatever their role (FR-02).
     *
     * @throws AuthorizationException if nobody is signed in
     */
    public void requireSignedIn() throws AuthorizationException {
        if (currentUser == null) {
            throw new AuthorizationException("Please sign in first.");
        }
    }

    /**
     * Checks that a user with the given role is signed in (NFR-08).
     *
     * @param role the role the operation needs
     * @throws AuthorizationException if nobody is signed in, or the signed-in
     *                                user has a different role
     */
    public void requireRole(Role role) throws AuthorizationException {
        requireSignedIn();
        if (currentUser.getRole() != role) {
            throw new AuthorizationException("This action is only available to "
                    + (role == Role.ADMIN ? "administrators" : "borrowers") + ".");
        }
    }
}
