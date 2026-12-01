package equipmentReservation.view;

import equipmentReservation.controller.Controller;
import equipmentReservation.model.ModelEvent;
import equipmentReservation.model.Session;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;

/**
 * Sign-in screen (SRS Figure 1, FR-01): username, password, Exit and Sign In,
 * with the reason shown in a red box when sign-in fails (NFR-04).
 */
public class LoginView extends JFrameView {

    /** Serialization version (required because JFrame is serializable). */
    private static final long serialVersionUID = 1L;

    /** Username field. */
    private final JTextField username = new JTextField(20);

    /** Password field. */
    private final JPasswordField password = new JPasswordField(20);

    /** Error message box. */
    private final JLabel message = Ui.messageBox(300);

    /**
     * Builds the sign-in window.
     *
     * @param session    the session to sign in to
     * @param controller handles the "signIn" and "exit" gestures
     */
    public LoginView(Session session, Controller controller) {
        super(session, controller);
        Ui.title(this, "Sign In");
        JPanel form = new JPanel(new GridBagLayout());
        form.setBorder(BorderFactory.createEmptyBorder(18, 22, 8, 22));
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(6, 6, 6, 6);
        c.anchor = GridBagConstraints.WEST;
        c.gridx = 0;
        c.gridy = 0;
        form.add(new JLabel("Username"), c);
        c.gridy = 1;
        form.add(new JLabel("Password"), c);
        c.gridx = 1;
        c.gridy = 0;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.weightx = 1;
        form.add(username, c);
        c.gridy = 1;
        form.add(password, c);

        JButton exit = new JButton("Exit");
        JButton signIn = new JButton("Sign In");
        exit.addActionListener(e -> send("exit"));
        signIn.addActionListener(e -> send("signIn"));
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttons.add(exit);
        buttons.add(signIn);

        JPanel bottom = new JPanel(new BorderLayout(0, 6));
        bottom.setBorder(BorderFactory.createEmptyBorder(0, 22, 18, 22));
        bottom.add(buttons, BorderLayout.NORTH);
        bottom.add(message, BorderLayout.SOUTH);

        getContentPane().add(Ui.band("Sign In", "Sign in with your local account"), BorderLayout.NORTH);
        getContentPane().add(form, BorderLayout.CENTER);
        getContentPane().add(bottom, BorderLayout.SOUTH);
        getRootPane().setDefaultButton(signIn);
        pack();
        setResizable(false);
    }

    /**
     * Returns the typed username.
     *
     * @return the username text
     */
    public String getUsername() {
        return username.getText();
    }

    /**
     * Returns the typed password.
     *
     * @return the password text
     */
    public String getPassword() {
        return new String(password.getPassword());
    }

    /**
     * Shows why sign-in failed, clears the password and focuses it.
     *
     * @param text the reason
     */
    public void showError(String text) {
        Ui.showError(message, text);
        password.setText("");
        password.requestFocusInWindow();
    }

    /**
     * Nothing to refresh: the controller opens the next screen after sign-in.
     *
     * @param e the change event
     */
    @Override
    public void modelChanged(ModelEvent e) {
        // the controller handles navigation after sign-in
    }
}
