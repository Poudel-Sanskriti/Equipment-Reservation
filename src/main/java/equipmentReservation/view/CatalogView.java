package equipmentReservation.view;

import equipmentReservation.controller.Controller;
import equipmentReservation.model.Equipment;
import equipmentReservation.model.ModelEvent;
import equipmentReservation.model.ReservationSystem;
import equipmentReservation.model.User;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;

/**
 * Equipment catalog (SRS Figure 2, FR-03 to FR-05): search by name and
 * category, see each item's condition and status, and open the reservation
 * form. The home screen for every user; administrators also get buttons for
 * their screens. The period fields and the availability column are shown as
 * in the SRS but are added by the availability work (FR-06, FR-07).
 */
public class CatalogView extends JFrameView {

    /** Serialization version (required because JFrame is serializable). */
    private static final long serialVersionUID = 1L;

    /** Text shown in the category filter for "no filter". */
    public static final String ALL_CATEGORIES = "All categories";

    /** Text shown in cells that are not available yet. */
    private static final String NOT_YET = "—";

    /** Name search field. */
    private final JTextField name = new JTextField(14);

    /** Category filter. */
    private final JComboBox<String> category = new JComboBox<>();

    /** Requested start (availability work). */
    private final JTextField start = new JTextField(14);

    /** Requested end (availability work). */
    private final JTextField end = new JTextField(14);

    /** Catalog table. */
    private final JTable table = Ui.table("ID", "Name", "Category", "Condition", "Status",
            "Availability for period");

    /** Error, empty-result and confirmation messages. */
    private final JLabel message = Ui.messageBox();

    /**
     * Builds the catalog window for the signed-in user.
     *
     * @param model      the reservation system
     * @param controller handles this screen's gestures
     * @param user       the signed-in user, shown in the header
     */
    public CatalogView(ReservationSystem model, Controller controller, User user) {
        super(model, controller);
        Ui.title(this, "Equipment Catalog");

        JButton signOut = new JButton("Sign out");
        signOut.addActionListener(e -> send("signOut"));

        JButton search = new JButton("Search");
        JButton clear = new JButton("Clear");
        search.addActionListener(e -> send("search"));
        clear.addActionListener(e -> send("clear"));
        name.addActionListener(e -> send("search"));
        category.addActionListener(e -> {
            if (category.getItemCount() > 0) {
                send("search");
            }
        });

        String later = "Coming with the availability check (Track A, FR-06)";
        Ui.comingSoon(start, later);
        Ui.comingSoon(end, later);
        start.setText("YYYY-MM-DD HH:mm");
        end.setText("YYYY-MM-DD HH:mm");

        JPanel row1 = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 2));
        row1.add(new JLabel("Name"));
        row1.add(name);
        row1.add(Box.createHorizontalStrut(8));
        row1.add(new JLabel("Category"));
        row1.add(category);
        JPanel row2 = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 2));
        row2.add(new JLabel("Start"));
        row2.add(start);
        row2.add(new JLabel("End"));
        row2.add(end);
        row2.add(Box.createHorizontalStrut(8));
        row2.add(search);
        row2.add(clear);
        JPanel filters = new JPanel();
        filters.setLayout(new BoxLayout(filters, BoxLayout.Y_AXIS));
        filters.setBorder(BorderFactory.createEmptyBorder(10, 8, 6, 8));
        filters.add(row1);
        filters.add(row2);

        JPanel top = new JPanel(new BorderLayout());
        top.add(Ui.header("Equipment Catalog", user, signOut), BorderLayout.NORTH);
        top.add(filters, BorderLayout.CENTER);

        int[] widths = {60, 170, 85, 75, 115, 150};
        for (int i = 0; i < widths.length; i++) {
            table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        }
        table.getColumnModel().getColumn(4).setCellRenderer(Ui.statusRenderer());
        JScrollPane scroll = new JScrollPane(table);
        scroll.setPreferredSize(new Dimension(740, 300));
        scroll.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createEmptyBorder(0, 12, 0, 12), scroll.getBorder()));

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        if (user.isAdmin()) {
            String[][] admin = {{"Equipment…", "adminEquipment"}, {"Checkout & Return…", "adminCheckout"},
                {"Maintenance…", "adminMaintenance"}, {"Settings…", "adminSettings"}};
            for (String[] a : admin) {
                JButton b = new JButton(a[0]);
                b.addActionListener(e -> send(a[1]));
                actions.add(b);
            }
        } else {
            JButton mine = new JButton("My Reservations");
            JButton reserve = new JButton("Reserve Selected…");
            mine.addActionListener(e -> send("myReservations"));
            reserve.addActionListener(e -> send("reserveSelected"));
            actions.add(mine);
            actions.add(reserve);
        }
        JPanel bottom = new JPanel(new BorderLayout(0, 4));
        bottom.setBorder(BorderFactory.createEmptyBorder(4, 10, 8, 10));
        bottom.add(message, BorderLayout.NORTH);
        bottom.add(actions, BorderLayout.SOUTH);

        getContentPane().add(top, BorderLayout.NORTH);
        getContentPane().add(scroll, BorderLayout.CENTER);
        getContentPane().add(bottom, BorderLayout.SOUTH);
        getRootPane().setDefaultButton(search);
        pack();
        setMinimumSize(getSize());
    }

    /**
     * Fills the category filter with "All categories" followed by the given categories.
     *
     * @param categories the categories in the catalog
     */
    public void setCategories(List<String> categories) {
        category.removeAllItems();
        category.addItem(ALL_CATEGORIES);
        for (String c : categories) {
            category.addItem(c);
        }
        category.setSelectedIndex(0);
    }

    /**
     * Returns the typed name search.
     *
     * @return the name text, possibly blank
     */
    public String getNameQuery() {
        return name.getText();
    }

    /**
     * Returns the selected category.
     *
     * @return the category, or {@code null} for "All categories"
     */
    public String getSelectedCategory() {
        Object c = category.getSelectedItem();
        return c == null || ALL_CATEGORIES.equals(c) ? null : c.toString();
    }

    /**
     * Resets the name and category filters.
     */
    public void clearFilters() {
        name.setText("");
        if (category.getItemCount() > 0) {
            category.setSelectedIndex(0);
        }
    }

    /**
     * Shows items in the table; shows the empty-result message when there are none (FR-04).
     *
     * @param items the items to show
     */
    public void showResults(List<Equipment> items) {
        DefaultTableModel m = (DefaultTableModel) table.getModel();
        m.setRowCount(0);
        for (Equipment e : items) {
            m.addRow(new Object[] {e.getId(), e.getName(), e.getCategory(), Ui.pretty(e.getCondition()),
                Ui.pretty(e.getOperationalStatus()), NOT_YET});
        }
        Ui.fitColumns(table);
        if (items.isEmpty()) {
            Ui.showInfo(message, "No equipment matches your search.");
        }
    }

    /**
     * Returns the id of the selected row.
     *
     * @return the selected item's id, or {@code null} if no row is selected
     */
    public String getSelectedEquipmentId() {
        int row = table.getSelectedRow();
        return row < 0 ? null : table.getModel().getValueAt(table.convertRowIndexToModel(row), 0).toString();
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
     * Shows a confirmation in the green message box.
     *
     * @param text the confirmation
     */
    public void showInfo(String text) {
        Ui.showInfo(message, text);
    }

    /**
     * Hides the message box.
     */
    public void clearMessage() {
        Ui.clear(message);
    }

    /**
     * Nothing to refresh yet; availability will be refreshed here later.
     *
     * @param e the change event
     */
    @Override
    public void modelChanged(ModelEvent e) {
        // availability (Track A) will refresh the table when reservations change
    }
}
