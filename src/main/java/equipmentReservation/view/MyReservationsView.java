package equipmentReservation.view;

import equipmentReservation.controller.Controller;
import equipmentReservation.model.ModelEvent;
import equipmentReservation.model.Reservation;
import equipmentReservation.model.ReservationSystem;
import equipmentReservation.model.User;
import equipmentReservation.util.DateTimes;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;

/**
 * My Reservations (SRS Figure 4, FR-19): the signed-in borrower's
 * reservations. The History tab, the pickup deadline and cancelling are shown
 * as in the SRS but are added by the expiration and cancellation work
 * (FR-15 to FR-18).
 */
public class MyReservationsView extends JFrameView {

    /** Serialization version (required because JFrame is serializable). */
    private static final long serialVersionUID = 1L;

    /** Text shown in cells that are not available yet. */
    private static final String NOT_YET = "—";

    /** Reservations table. */
    private final JTable table = Ui.table("Reservation", "Item", "Start", "End", "Pickup by", "Status");

    /** Error and empty-list messages. */
    private final JLabel message = Ui.messageBox();

    /**
     * Builds the window for the signed-in borrower.
     *
     * @param model      the reservation system
     * @param controller handles this screen's gestures
     * @param user       the signed-in borrower, shown in the header
     */
    public MyReservationsView(ReservationSystem model, Controller controller, User user) {
        super(model, controller);
        Ui.title(this, "My Reservations");

        JButton signOut = new JButton("Sign out");
        signOut.addActionListener(e -> send("signOut"));

        JScrollPane scroll = new JScrollPane(table);
        scroll.setPreferredSize(new Dimension(760, 220));
        int[] widths = {105, 190, 125, 125, 120, 80};
        for (int i = 0; i < widths.length; i++) {
            table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        }
        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Active", scroll);
        tabs.addTab("History", new JPanel());
        tabs.setEnabledAt(1, false);
        tabs.setToolTipTextAt(1, "Coming with expiration and cancellation (Track A, FR-19)");
        JPanel center = new JPanel(new BorderLayout());
        center.setBorder(BorderFactory.createEmptyBorder(8, 10, 0, 10));
        center.add(tabs, BorderLayout.CENTER);

        JButton back = new JButton("Back to Catalog");
        JButton cancel = new JButton("Cancel Selected Reservation");
        back.addActionListener(e -> send("backToCatalog"));
        Ui.comingSoon(cancel, "Coming with cancellation (Track A, FR-18)");
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttons.add(back);
        buttons.add(cancel);
        JPanel bottom = new JPanel(new BorderLayout(0, 4));
        bottom.setBorder(BorderFactory.createEmptyBorder(4, 10, 8, 10));
        bottom.add(message, BorderLayout.NORTH);
        bottom.add(buttons, BorderLayout.SOUTH);

        getContentPane().add(Ui.header("My Reservations", user, signOut), BorderLayout.NORTH);
        getContentPane().add(center, BorderLayout.CENTER);
        getContentPane().add(bottom, BorderLayout.SOUTH);
        pack();
        setMinimumSize(getSize());
    }

    /**
     * Shows the borrower's reservations, or a note when there are none.
     *
     * @param list the reservations, ordered by start
     */
    public void showReservations(List<Reservation> list) {
        DefaultTableModel m = (DefaultTableModel) table.getModel();
        m.setRowCount(0);
        for (Reservation r : list) {
            m.addRow(new Object[] {r.getId(), r.getItem().getId() + " " + r.getItem().getName(),
                DateTimes.format(r.getStart()), DateTimes.format(r.getEnd()), NOT_YET,
                Ui.pretty(r.getStatus())});
        }
        Ui.fitColumns(table);
        if (list.isEmpty()) {
            Ui.showInfo(message, "You have no reservations yet. Reserve an item from the catalog.");
        } else {
            Ui.clear(message);
        }
    }

    /**
     * Shows an error in the red message box (NFR-04).
     *
     * @param text the reason
     */
    public void showError(String text) {
        Ui.showError(message, text);
    }

    /**
     * Reloads the list when a reservation is created or changes status, for
     * example when the expiration timer expires one (FR-16). Events from the
     * timer thread are moved to the Swing event thread.
     *
     * @param e the change event
     */
    @Override
    public void modelChanged(ModelEvent e) {
        String command = e.getActionCommand();
        if (ReservationSystem.RESERVATION_ADDED.equals(command)
                || ReservationSystem.RESERVATIONS_CHANGED.equals(command)) {
            if (SwingUtilities.isEventDispatchThread()) {
                send("refresh");
            } else {
                SwingUtilities.invokeLater(() -> send("refresh"));
            }
        }
    }
}
