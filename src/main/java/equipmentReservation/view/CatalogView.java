package equipmentReservation.view;

import equipmentReservation.controller.Controller;
import equipmentReservation.model.Equipment;
import equipmentReservation.model.ModelEvent;
import equipmentReservation.model.ReservationSystem;
import equipmentReservation.model.User;
import equipmentReservation.util.DateTimes;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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
import javax.swing.SwingUtilities;
import javax.swing.RowSorter.SortKey;
import javax.swing.SortOrder;
import javax.swing.table.TableRowSorter;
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

    /** Text shown in the availability column when no period is entered. */
    private static final String NO_PERIOD = "—";

    /** Name search field. */
    private final JTextField name = new JTextField(14);

    /** Category filter. */
    private final JComboBox<String> category = new JComboBox<>();

    /** Requested start of the period to check (FR-06). */
    private final JTextField start = new JTextField(14);

    /** Requested end of the period to check (FR-06). */
    private final JTextField end = new JTextField(14);

    /** Catalog table. */
    private final JTable table = Ui.table("ID", "Name", "Category", "Condition", "Status",
            "Availability for period");

    /** Error, empty-result and confirmation messages. */
    private final JLabel message = Ui.messageBox();

    /** Sort options shown in the "Sort by" dropdown. */
    private static final String[] SORT_OPTIONS = {
        "ID", "Name (A–Z)", "Name (Z–A)", "Category", "Condition", "Status"};

    /** Reserve Selected… button (borrowers only); disabled for items that cannot be reserved. */
    private JButton reserveButton;

    /** The "Sort by" dropdown; the only way to change the order. */
    private final JComboBox<String> sortBy = new JComboBox<>(SORT_OPTIONS);

    /** "Showing N of T items". */
    private final JLabel count = new JLabel(" ");

    /** Live restrictions from checkout and maintenance. */
    private Map<String, String> restrictions = Map.of();

    /** Details panel: the selected item's name. */
    private final JLabel detailName = new JLabel();

    /** Details panel: id and category. */
    private final JLabel detailId = new JLabel();

    /** Details panel: description. */
    private final JLabel detailDescription = new JLabel();

    /** Details panel: condition and status. */
    private final JLabel detailState = new JLabel();

    /** Details panel: why the selected item cannot be reserved, shown in red; empty otherwise. */
    private final JLabel detailNote = new JLabel(" ");

    /** The items currently in the table, by id, for the details panel. */
    private final transient Map<String, Equipment> shown = new LinkedHashMap<>();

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

        String tip = "Enter a period as " + DateTimes.PATTERN + " to check availability; leave both empty to see all items.";
        start.setToolTipText(tip);
        end.setToolTipText(tip);
        start.addActionListener(e -> send("search"));
        end.addActionListener(e -> send("search"));

        JPanel row1 = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 2));
        row1.add(new JLabel("Name"));
        row1.add(name);
        row1.add(Box.createHorizontalStrut(8));
        row1.add(new JLabel("Category"));
        row1.add(category);
        row1.add(Box.createHorizontalStrut(8));
        row1.add(new JLabel("Sort by"));
        row1.add(sortBy);
        sortBy.addActionListener(e -> applySort());
        JPanel row2 = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 2));
        row2.add(new JLabel("Start"));
        row2.add(start);
        row2.add(new JLabel("End"));
        row2.add(end);
        row2.add(Box.createHorizontalStrut(8));
        row2.add(search);
        row2.add(clear);
        JLabel format = new JLabel(DateTimes.PATTERN);
        format.setFont(format.getFont().deriveFont(Font.ITALIC, format.getFont().getSize2D() - 1));
        row2.add(format);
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
        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                showDetails();
            }
        });
        if (!user.isAdmin()) {
            table.addMouseListener(new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent e) {
                    int row = table.rowAtPoint(e.getPoint());
                    if (e.getClickCount() == 2 && row >= 0) {
                        table.setRowSelectionInterval(row, row);
                        send("reserveSelected");
                    }
                }
            });
        }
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
            reserveButton = reserve;
            mine.addActionListener(e -> send("myReservations"));
            reserve.addActionListener(e -> send("reserveSelected"));
            actions.add(mine);
            actions.add(reserve);
        }
        detailName.setFont(detailName.getFont().deriveFont(Font.BOLD, detailName.getFont().getSize2D() + 2));
        JPanel details = new JPanel();
        details.setLayout(new BoxLayout(details, BoxLayout.Y_AXIS));
        details.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createTitledBorder("Item details"), BorderFactory.createEmptyBorder(2, 8, 6, 8)));
        details.add(detailName);
        details.add(detailId);
        details.add(Box.createVerticalStrut(4));
        details.add(detailDescription);
        details.add(Box.createVerticalStrut(4));
        details.add(detailState);
        details.add(Box.createVerticalStrut(2));
        detailNote.setForeground(Theme.BAD);
        detailNote.setFont(detailNote.getFont().deriveFont(Font.BOLD));
        details.add(detailNote);
        showDetails();

        JPanel bottom = new JPanel(new BorderLayout(0, 6));
        bottom.setBorder(BorderFactory.createEmptyBorder(6, 12, 8, 12));
        bottom.add(details, BorderLayout.NORTH);
        bottom.add(message, BorderLayout.CENTER);
        bottom.add(actions, BorderLayout.SOUTH);

        count.setBorder(BorderFactory.createEmptyBorder(0, 14, 4, 14));
        top.add(count, BorderLayout.SOUTH);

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
     * Returns the typed start of the period to check.
     *
     * @return the start text, possibly blank
     */
    public String getPeriodStart() {
        return start.getText().trim();
    }

    /**
     * Returns the typed end of the period to check.
     *
     * @return the end text, possibly blank
     */
    public String getPeriodEnd() {
        return end.getText().trim();
    }

    /**
     * Resets the name, category and period filters.
     */
    public void clearFilters() {
        name.setText("");
        start.setText("");
        end.setText("");
        if (category.getItemCount() > 0) {
            category.setSelectedIndex(0);
        }
    }

    /**
     * Shows items in the table and the result count; shows the empty-result
     * message when there are none (FR-04).
     *
     * @param items the items to show
     * @param total how many items the whole catalog has
     */
    public void showResults(List<Equipment> items, int total) {
        showResults(items, total, Map.of());
    }

    /**
     * Shows the catalog results and any current restrictions.
     * @param items the matching equipment
     * @param total the total catalog size
     * @param restrictions current restrictions keyed by equipment ID
     */
    public void showResults(List<Equipment> items, int total, Map<String, String> restrictions) {
        showResults(items, total, restrictions, null);
    }

    /**
     * Shows the catalog results, current restrictions, and availability for the
     * requested period (FR-06, FR-07).
     * @param items the matching equipment
     * @param total the total catalog size
     * @param restrictions current restrictions keyed by equipment ID
     * @param unavailable why each item is unavailable for the requested period, keyed by
     *                    equipment ID, or {@code null} when no period was entered
     */
    public void showResults(List<Equipment> items, int total, Map<String, String> restrictions,
            Map<String, String> unavailable) {
        this.restrictions = restrictions;
        Ui.markField(start, false);
        Ui.markField(end, false);
        DefaultTableModel m = (DefaultTableModel) table.getModel();
        table.clearSelection();
        table.setRowSorter(null);
        m.setRowCount(0);
        shown.clear();
        count.setText("<html>Showing <b>" + items.size() + "</b> of <b>" + total + "</b> items</html>");
        for (Equipment e : items) {
            shown.put(e.getId(), e);
            m.addRow(new Object[] {e.getId(), e.getName(), e.getCategory(), Ui.pretty(e.getCondition()),
                Ui.pretty(e.getOperationalStatus()), availability(e.getId(), unavailable)});
        }
        TableRowSorter<DefaultTableModel> sorter = new TableRowSorter<>(m);
        for (int col = 0; col < m.getColumnCount(); col++) {
            sorter.setSortable(col, false);
        }
        table.setRowSorter(sorter);
        applySort();
        Ui.fitColumns(table);
        if (items.isEmpty()) {
            Ui.showInfo(message, "No equipment matches your search.");
        }
    }

    /**
     * Returns the text for an item's availability cell.
     * @param id the equipment ID
     * @param unavailable reasons for the requested period, or {@code null} when no period was entered
     * @return "Available", "Unavailable – reason", or a dash when no period was entered
     */
    private String availability(String id, Map<String, String> unavailable) {
        if (unavailable == null) {
            return restrictions.containsKey(id) ? "Unavailable – " + restrictions.get(id) : NO_PERIOD;
        }
        return unavailable.containsKey(id) ? "Unavailable – " + unavailable.get(id) : "Available";
    }

    /**
     * Orders the table by the option chosen in "Sort by". Category, Condition
     * and Status break ties by name. Clicking a heading does not sort.
     */
    private void applySort() {
        if (!(table.getRowSorter() instanceof TableRowSorter<?> sorter)) {
            return;
        }
        SortKey byName = new SortKey(1, SortOrder.ASCENDING);
        List<SortKey> keys = switch (sortBy.getSelectedIndex()) {
            case 1 -> List.of(byName);
            case 2 -> List.of(new SortKey(1, SortOrder.DESCENDING));
            case 3 -> List.of(new SortKey(2, SortOrder.ASCENDING), byName);
            case 4 -> List.of(new SortKey(3, SortOrder.ASCENDING), byName);
            case 5 -> List.of(new SortKey(4, SortOrder.DESCENDING), byName);
            default -> List.of(new SortKey(0, SortOrder.ASCENDING));
        };
        sorter.setSortKeys(keys);
        showDetails();
    }

    /**
     * Shows the selected item's name, id, category, description, condition and
     * status in the details panel (FR-03), or a hint when nothing is selected.
     */
    private void showDetails() {
        Equipment e = shown.get(String.valueOf(getSelectedEquipmentId()));
        String reason = e == null ? null : ReservationSystem.unavailableReason(e);
        if (e != null && restrictions.containsKey(e.getId())) {
            reason = e.getId() + " is " + restrictions.get(e.getId()) + " and cannot be reserved.";
        }
        if (reserveButton != null) {
            reserveButton.setEnabled(reason == null);
            reserveButton.setToolTipText(reason);
        }
        detailNote.setText(reason == null ? " " : "Can't be reserved: " + reason.replace(" and cannot be reserved", ""));
        if (e == null) {
            detailName.setText("No item selected");
            detailId.setText("Select an item to see its details.");
            detailDescription.setText(" ");
            detailState.setText(" ");
            return;
        }
        detailName.setText(e.getName());
        detailId.setText(e.getId() + " · " + e.getCategory());
        String description = e.getDescription().isBlank() ? "No description." : e.getDescription();
        detailDescription.setText("<html><body style='width:520px'>" + description.replace("&", "&amp;")
                .replace("<", "&lt;") + "</body></html>");
        String color = e.isOperational() ? "#1E7B3A" : "#B01E2B";
        detailState.setText("<html>Condition: <b>" + Ui.pretty(e.getCondition()) + "</b> &nbsp; Status: <b>"
                + "<font color='" + color + "'>" + Ui.pretty(e.getOperationalStatus()) + "</font></b></html>");
    }

    /**
     * Returns the id of the selected row.
     *
     * @return the selected item's id, or {@code null} if no row is selected
     */
    public String getSelectedEquipmentId() {
        int row = table.getSelectedRow();
        if (row < 0 || row >= table.getRowCount()) {
            return null;
        }
        int modelRow = table.convertRowIndexToModel(row);
        return modelRow < 0 || modelRow >= table.getModel().getRowCount()
                ? null : table.getModel().getValueAt(modelRow, 0).toString();
    }

    /**
     * Shows a period error and marks the field that holds it in red; the typed
     * text stays in the fields for correction (NFR-04).
     *
     * @param field "start" or "end", or {@code null} to mark neither
     * @param text  the error message
     */
    public void showPeriodError(String field, String text) {
        Ui.markField(start, "start".equals(field));
        Ui.markField(end, "end".equals(field));
        Ui.showError(message, text);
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
     * Refreshes the table when reservations are added, cancelled or expired, so
     * the availability column stays current (FR-07).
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
