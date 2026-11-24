package equipmentReservation.controller;

import equipmentReservation.model.AuthorizationException;
import equipmentReservation.model.Session;
import equipmentReservation.model.ValidationException;
import equipmentReservation.view.LoginView;
import java.sql.SQLException;

/**
 * Handles the sign-in screen's gestures: "signIn" and "exit" (FR-01).
 */
public class LoginController extends AbstractController {

    /** Opens the next screen. */
    private final AppNavigator navigator;

    /** The session to sign in to. */
    private final Session session;

    /**
     * Creates the controller.
     *
     * @param navigator opens the next screen
     * @param session   the session to sign in to
     */
    public LoginController(AppNavigator navigator, Session session) {
        this.navigator = navigator;
        this.session = session;
        setModel(session);
    }

    /**
     * Handles a gesture from the sign-in screen.
     *
     * @param option "signIn" or "exit"
     */
    @Override
    public void operation(String option) {
        LoginView view = (LoginView) getView();
        switch (option) {
            case "signIn" -> {
                try {
                    session.signIn(view.getUsername(), view.getPassword());
                    navigator.showCatalog();
                } catch (ValidationException | AuthorizationException e) {
                    view.showError(e.getMessage());
                } catch (SQLException e) {
                    view.showError("Could not read the database: " + e.getMessage());
                }
            }
            case "exit" -> navigator.exit();
            default -> throw new IllegalArgumentException("Unknown gesture: " + option);
        }
    }
}
