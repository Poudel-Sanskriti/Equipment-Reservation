package test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import equipmentReservation.model.AuthorizationException;
import equipmentReservation.model.Role;
import equipmentReservation.model.Session;
import equipmentReservation.model.User;
import equipmentReservation.model.ValidationException;
import equipmentReservation.model.persistence.Database;
import equipmentReservation.model.persistence.SampleDataSeeder;
import equipmentReservation.model.persistence.UserRepository;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Tests for {@link Session}: sign-in against stored salted hashes (FR-01,
 * NFR-08), sign-out (FR-02) and role checks enforced in the model (NFR-08).
 * Uses the sample accounts admin1/admin123 and jsmith/password1.
 */
class SessionTest {

    @TempDir
    Path dir;

    private Session session;
    private final List<String> events = new ArrayList<>();

    @BeforeEach
    void setUp() throws Exception {
        Database db = new Database(dir.resolve("test.db").toString());
        db.createSchema();
        new SampleDataSeeder(db).seedIfEmpty();
        session = new Session(new UserRepository(db));
        session.addModelListener(e -> events.add(e.getActionCommand()));
    }

    @Test
    void validCredentialsSignInWithStoredRole() throws Exception {
        User u = session.signIn("admin1", "admin123");
        assertEquals("admin1", u.getUsername());
        assertEquals(Role.ADMIN, session.getCurrentUser().getRole());
        assertTrue(session.isSignedIn());
    }

    @Test
    void wrongPasswordIsRejectedAndStaysSignedOut() {
        AuthorizationException e = assertThrows(AuthorizationException.class,
                () -> session.signIn("jsmith", "wrong"));
        assertEquals(Session.INVALID_CREDENTIALS, e.getMessage());
        assertFalse(session.isSignedIn());
        assertNull(session.getCurrentUser());
    }

    @Test
    void unknownUserGetsTheSameMessageAsWrongPassword() {
        AuthorizationException e = assertThrows(AuthorizationException.class,
                () -> session.signIn("nobody", "password1"));
        assertEquals(Session.INVALID_CREDENTIALS, e.getMessage());
    }

    @Test
    void blankFieldsAreNamed() {
        ValidationException u = assertThrows(ValidationException.class, () -> session.signIn("  ", "x"));
        assertTrue(u.getMessage().contains("Username"));
        ValidationException p = assertThrows(ValidationException.class, () -> session.signIn("jsmith", ""));
        assertTrue(p.getMessage().contains("Password"));
    }

    @Test
    void signOutClearsTheUser() throws Exception {
        session.signIn("jsmith", "password1");
        session.signOut();
        assertFalse(session.isSignedIn());
        assertNull(session.getCurrentUser());
    }

    @Test
    void requireRoleChecksTheStoredRole() throws Exception {
        session.signIn("admin1", "admin123");
        assertDoesNotThrow(() -> session.requireRole(Role.ADMIN));
        session.signIn("jsmith", "password1");
        assertThrows(AuthorizationException.class, () -> session.requireRole(Role.ADMIN));
        assertDoesNotThrow(() -> session.requireRole(Role.BORROWER));
    }

    @Test
    void requireRoleFailsWhenSignedOut() throws Exception {
        assertThrows(AuthorizationException.class, () -> session.requireRole(Role.BORROWER));
        session.signIn("admin1", "admin123");
        session.signOut();
        assertThrows(AuthorizationException.class, () -> session.requireRole(Role.ADMIN));
    }

    @Test
    void listenersHearSignInAndSignOutButNotFailures() throws Exception {
        assertThrows(AuthorizationException.class, () -> session.signIn("jsmith", "wrong"));
        session.signIn("jsmith", "password1");
        session.signOut();
        assertEquals(List.of(Session.SIGNED_IN, Session.SIGNED_OUT), events);
    }
}
