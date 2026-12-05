package equipmentReservation.view;

import equipmentReservation.controller.Controller;
import equipmentReservation.model.ExpirationService;
import equipmentReservation.model.ModelEvent;
import equipmentReservation.model.Reservation;
import equipmentReservation.model.ReservationStatus;
import equipmentReservation.model.ReservationSystem;
import equipmentReservation.model.User;
import equipmentReservation.util.DateTimes;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;

/**
 * My Reservations (SRS Figure 4, FR-18, FR-19): the signed-in borrower's
 * current reservations with their pickup deadline on the Active tab, every
 * reservation on the History tab, and cancelling an active one.
 */
public class MyReservationsView extends JFrameView {

    /** Serialization version (required because JFrame is serializable). */
    private static final long serialVersionUID = 1L;

    /** Text shown in cells that are not available yet. */
    private static final String NOT_YET = "—";

    /** Active tab: active and checked-out reservations. */
    private final JTable table = Ui.table("Reservation", "Item", "Start", "End", "Pick up by", "Status");

    /** History tab: every reservation, newest first. */
    private final JTable history = Ui.table("Reservation", "Item", "Start", "End", "Status",
            "Checked out", "Returned");

    /** The two tabs. */
    private final JTabbedPane tabs = new JTabbedPane();

    /** Cancels the selected active reservation. */
    private final JButton cancel = new JButton("Cancel Selected Reservation");

    /** Reservations shown on the Active tab, in row order. */
    private final List<Reservation> activeRows = new ArrayList<>();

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
        JScrollPane historyScroll = new JScrollPane(history);
        historyScroll.setPreferredSize(new Dimension(760, 220));
        tabs.addTab("Active", scroll);
        tabs.addTab("History", historyScroll);
        tabs.addChangeListener(e -> cancel.setEnabled(tabs.getSelectedIndex() == 0));
        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && table.getSelectedRow() >= 0) {
                Ui.clear(message);
            }
        });
        JPanel center = new JPanel(new BorderLayout());
        center.setBorder(BorderFactory.createEmptyBorder(8, 10, 0, 10));
        center.add(tabs, BorderLayout.CENTER);

        JButton back = new JButton("Back to Catalog");
        back.addActionListener(e -> send("backToCatalog"));
        cancel.addActionListener(e -> send("cancel"));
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
     * Shows the borrower's reservations: active and checked-out ones with
     * their pickup deadline on the Active tab, every one on the History tab
     * (FR-19), or a note when there are none.
     *
     * @param list          all of the borrower's reservations
     * @param windowMinutes the pickup window, used for the "Pick up by" column (FR-15)
     * @param checkouts     checkout and return times keyed by reservation ID, for the History tab
     */
    public void showReservations(List<Reservation> list, int windowMinutes,
            Map<String, ReservationSystem.CheckoutTimes> checkouts) {
        DefaultTableModel active = (DefaultTableModel) table.getModel();
        active.setRowCount(0);
        activeRows.clear();
        List<Reservation> current = new ArrayList<>(list);
        current.removeIf(r -> r.getStatus() != ReservationStatus.ACTIVE
                && r.getStatus() != ReservationStatus.CHECKED_OUT);
        current.sort(Comparator.comparing(Reservation::getStart).thenComparing(Reservation::getId));
        for (Reservation r : current) {
            activeRows.add(r);
            String pickup = r.getStatus() == ReservationStatus.ACTIVE
                    ? DateTimes.format(ExpirationService.pickupDeadline(r, windowMinutes)) : NOT_YET;
            active.addRow(new Object[] {r.getId(), itemText(r), DateTimes.format(r.getStart()),
                DateTimes.format(r.getEnd()), pickup, Ui.pretty(r.getStatus())});
        }
        DefaultTableModel past = (DefaultTableModel) history.getModel();
        past.setRowCount(0);
        List<Reservation> all = new ArrayList<>(list);
        all.sort(Comparator.comparing(Reservation::getStart).thenComparing(Reservation::getId).reversed());
        for (Reservation r : all) {
            ReservationSystem.CheckoutTimes times = checkouts.get(r.getId());
            past.addRow(new Object[] {r.getId(), itemText(r), DateTimes.format(r.getStart()),
                DateTimes.format(r.getEnd()), Ui.pretty(r.getStatus()),
                times == null ? NOT_YET : DateTimes.format(times.checkedOutAt()),
                times == null || times.returnedAt() == null ? NOT_YET : DateTimes.format(times.returnedAt())});
        }
        Ui.fitColumns(table);
        Ui.fitColumns(history);
        if (list.isEmpty()) {
            Ui.showInfo(message, "You have no reservations yet. Reserve an item from the catalog.");
        } else {
            Ui.clear(message);
        }
    }

    /**
     * Returns the reservation selected on the Active tab.
     *
     * @return the selected reservation, or {@code null} if none is selected
     *         or the History tab is showing
     */
    public Reservation getSelectedActiveReservation() {
        int row = table.getSelectedRow();
        if (tabs.getSelectedIndex() != 0 || row < 0) {
            return null;
        }
        return activeRows.get(table.convertRowIndexToModel(row));
    }

    /**
     * Asks the borrower to confirm cancelling a reservation (FR-18).
     *
     * @param r the reservation to cancel
     * @return {@code true} if the borrower chose Yes
     */
    public boolean confirmCancel(Reservation r) {
        return JOptionPane.showConfirmDialog(this, "Cancel " + r.getId() + " for " + itemText(r) + "?",
                "Cancel Reservation", JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION;
    }

    /**
     * Shows a confirmation in the green message box.
     *
     * @param text the message
     */
    public void showInfo(String text) {
        Ui.showInfo(message, text);
    }

    /**
     * Formats a reservation's item as "EQ-004 Canon EOS R50".
     *
     * @param r the reservation
     * @return the item's ID and name
     */
    private static String itemText(Reservation r) {
        return r.getItem().getId() + " " + r.getItem().getName();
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
