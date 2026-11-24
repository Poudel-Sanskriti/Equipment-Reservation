package equipmentReservation.view;

import equipmentReservation.model.User;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Font;
import java.util.Locale;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableModel;

/**
 * Shared look for every screen, so labels, buttons, tables and messages are
 * consistent (SRS §3.1) and errors are shown inside the screen with their
 * reason (NFR-04).
 */
final class Ui {

    /** Application name, the first part of every window title. */
    static final String APP_NAME = "Equipment Reservation System";

    /** Text and border colour of error messages. */
    private static final Color ERROR_FG = new Color(0xB0, 0x1E, 0x2B);

    /** Background of error messages. */
    private static final Color ERROR_BG = new Color(0xFD, 0xEC, 0xEE);

    /** Text and border colour of confirmation messages. */
    private static final Color INFO_FG = new Color(0x1E, 0x6B, 0x34);

    /** Background of confirmation messages. */
    private static final Color INFO_BG = new Color(0xE8, 0xF5, 0xEC);

    /** Not instantiable. */
    private Ui() {
    }

    /**
     * Sets the window title to "Equipment Reservation System - screen".
     *
     * @param frame  the window
     * @param screen the screen name
     */
    static void title(JFrame frame, String screen) {
        frame.setTitle(APP_NAME + " - " + screen);
        frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
    }

    /** Client property holding the width, in pixels, at which a message box wraps. */
    private static final String WRAP = "wrapWidth";

    /**
     * Creates an empty, hidden message box that uses the full width available.
     *
     * @return the message label
     */
    static JLabel messageBox() {
        return messageBox(0);
    }

    /**
     * Creates an empty, hidden message box for errors and confirmations.
     *
     * @param wrapWidth width in pixels at which long messages wrap onto more
     *                  lines, so small windows do not grow sideways; 0 for no wrapping
     * @return the message label
     */
    static JLabel messageBox(int wrapWidth) {
        JLabel box = new JLabel(" ");
        box.setOpaque(true);
        box.setVisible(false);
        box.putClientProperty(WRAP, wrapWidth);
        return box;
    }

    /**
     * Shows an error in a red box.
     *
     * @param box     the message box
     * @param message the reason, as text the user can act on
     */
    static void showError(JLabel box, String message) {
        show(box, message, ERROR_FG, ERROR_BG);
    }

    /**
     * Shows a confirmation or note in a green box.
     *
     * @param box     the message box
     * @param message the text to show
     */
    static void showInfo(JLabel box, String message) {
        show(box, message, INFO_FG, INFO_BG);
    }

    /**
     * Hides the message box.
     *
     * @param box the message box
     */
    static void clear(JLabel box) {
        box.setText(" ");
        box.setVisible(false);
        relayout(box);
    }

    /**
     * Makes room for a message that appeared or disappeared. Fixed-size
     * windows are resized to fit; resizable windows keep the size the user
     * chose.
     *
     * @param box the message box that changed
     */
    private static void relayout(JLabel box) {
        if (box.getTopLevelAncestor() instanceof JFrame f) {
            if (f.isResizable()) {
                f.getContentPane().revalidate();
                f.getContentPane().repaint();
            } else {
                f.pack();
            }
        }
    }

    /**
     * Fills and shows a message box.
     *
     * @param box     the message box
     * @param message the text
     * @param fg      text and border colour
     * @param bg      background colour
     */
    private static void show(JLabel box, String message, Color fg, Color bg) {
        Object wrap = box.getClientProperty(WRAP);
        String style = wrap instanceof Integer w && w > 0 ? "<body style='width:" + w + "px'>" : "";
        box.setText("<html>" + style + escape(message) + "</html>");
        box.setForeground(fg);
        box.setBackground(bg);
        box.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(fg), BorderFactory.createEmptyBorder(6, 8, 6, 8)));
        box.setVisible(true);
        relayout(box);
    }

    /**
     * Escapes text for use inside an HTML label.
     *
     * @param s the text
     * @return the escaped text
     */
    private static String escape(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    /**
     * Builds the header bar: screen name on the left, the signed-in user and
     * a Sign out button on the right (FR-02).
     *
     * @param screen  the screen name
     * @param user    the signed-in user
     * @param signOut the Sign out button, already wired by the caller
     * @return the header panel
     */
    static JPanel header(String screen, User user, JButton signOut) {
        JPanel header = new JPanel(new BorderLayout());
        header.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, Color.LIGHT_GRAY),
                BorderFactory.createEmptyBorder(6, 10, 6, 10)));
        JLabel name = new JLabel(screen);
        name.setFont(name.getFont().deriveFont(Font.BOLD));
        header.add(name, BorderLayout.WEST);
        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        right.add(new JLabel("Signed in: " + user.getUsername() + " (" + pretty(user.getRole()) + ")"));
        right.add(signOut);
        header.add(right, BorderLayout.EAST);
        return header;
    }

    /**
     * Creates a read-only table that selects one row at a time.
     *
     * @param columns the column headings
     * @return the table; its model is a {@link DefaultTableModel}
     */
    static JTable table(String... columns) {
        DefaultTableModel model = new DefaultTableModel(columns, 0) {
            private static final long serialVersionUID = 1L;

            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        JTable table = new JTable(model);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.getTableHeader().setReorderingAllowed(false);
        table.setFillsViewportHeight(true);
        return table;
    }

    /**
     * Turns an enum constant such as NON_OPERATIONAL into "Non-operational".
     *
     * @param value the constant
     * @return the display text
     */
    static String pretty(Enum<?> value) {
        String s = value.name().toLowerCase(Locale.ROOT).replace('_', '-');
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    /**
     * Marks a component as not available yet and explains why in its tooltip.
     *
     * @param c   the component
     * @param why who will add it, for example "Coming with Track A (availability)"
     */
    static void comingSoon(JComponent c, String why) {
        c.setEnabled(false);
        c.setToolTipText(why);
    }

    /**
     * Gives a field a red border to show it holds the error, or removes it.
     *
     * @param c     the field
     * @param error {@code true} to mark it, {@code false} to clear the mark
     */
    static void markField(JComponent c, boolean error) {
        c.setBorder(error ? BorderFactory.createLineBorder(ERROR_FG, 2)
                : javax.swing.UIManager.getBorder("TextField.border"));
    }
}
