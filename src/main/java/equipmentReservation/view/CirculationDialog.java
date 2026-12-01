package equipmentReservation.view;

import equipmentReservation.model.Condition;
import equipmentReservation.model.Equipment;
import equipmentReservation.model.Reservation;
import equipmentReservation.model.ReservationStatus;
import equipmentReservation.model.admin.CirculationService;
import equipmentReservation.util.DateTimes;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.util.List;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableModel;

/** Administrator screens for checkout, return, overdue items, and maintenance. */
public final class CirculationDialog extends JDialog {
    /** Handles administrator queries and updates. */
    private final CirculationService service;
    /** Shows the latest successful operation. */
    private final JLabel message = new JLabel(" ");

    /**
     * Creates the requested administrator dialog.
     * @param owner the catalog window
     * @param service the circulation service
     * @param maintenance true to show maintenance instead of circulation tabs
     * @param equipment the items offered in the maintenance picker
     */
    public CirculationDialog(JFrame owner, CirculationService service, boolean maintenance,
                             List<Equipment> equipment) {
        super(owner, maintenance ? "Maintenance" : "Checkout & Return", true);
        this.service = service;
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        add(maintenance ? maintenancePanel(equipment) : circulationTabs());
        JPanel footer = new JPanel(new BorderLayout());
        footer.add(message, BorderLayout.CENTER);
        footer.add(button("Close", this::dispose), BorderLayout.EAST);
        add(footer, BorderLayout.SOUTH);
        setSize(850, 460);
        setLocationRelativeTo(owner);
    }

    /**
     * Builds the checkout, return, and overdue tabs.
     * @return the tabbed circulation panel
     */
    private JTabbedPane circulationTabs() {
        Grid pickups = new Grid("Reservation", "Borrower", "Item", "Start", "Pick up by", "Status");
        Grid returns = new Grid("Reservation", "Borrower", "Item", "Checked out", "Scheduled end");
        Grid overdue = new Grid("Reservation", "Borrower", "Item", "Scheduled end", "Overdue by");
        JTextField query = new JTextField(19);
        JComboBox<ReservationStatus> status = new JComboBox<>(ReservationStatus.values());
        status.insertItemAt(null, 0);
        status.setSelectedItem(ReservationStatus.ACTIVE);
        status.setRenderer((list, value, index, selected, focus) ->
                new JLabel(value == null ? "All statuses" : Ui.pretty(value)));
        JComboBox<Condition> condition = new JComboBox<>(Condition.values());

        Action refresh = () -> {
            var found = service.search(query.getText(), (ReservationStatus) status.getSelectedItem());
            var open = service.openCheckouts();
            pickups.clear();
            for (var pickup : found) {
                Reservation r = pickup.reservation();
                pickups.add(r.getId(), r.getBorrower().getUsername(), itemLabel(r.getItem()),
                        DateTimes.format(r.getStart()), DateTimes.format(pickup.deadline()),
                        Ui.pretty(pickup.status()));
            }
            returns.clear();
            overdue.clear();
            for (var checkout : open) {
                Reservation r = checkout.reservation();
                returns.add(r.getId(), r.getBorrower().getUsername(), itemLabel(r.getItem()),
                        DateTimes.format(checkout.checkoutTime()), DateTimes.format(r.getEnd()));
                if (!checkout.overdue().isZero()) {
                    long minutes = checkout.overdue().toMinutes();
                    overdue.add(r.getId(), r.getBorrower().getUsername(), itemLabel(r.getItem()),
                            DateTimes.format(r.getEnd()), minutes / 60 + " h " + minutes % 60 + " min");
                }
            }
        };

        JPanel checkoutActions = new JPanel();
        checkoutActions.add(new JLabel("Borrower or item"));
        checkoutActions.add(query);
        checkoutActions.add(status);
        checkoutActions.add(button("Find", refresh));
        checkoutActions.add(button("Check Out Selected", () -> {
            String id = pickups.selectedId();
            message.setText(id + " checked out at " + DateTimes.format(service.checkOut(id)) + ".");
            refresh.run();
        }));
        query.addActionListener(event -> run(refresh));

        JPanel returnActions = new JPanel();
        returnActions.add(new JLabel("Return condition"));
        returnActions.add(condition);
        returnActions.add(button("Record Return", () -> {
            String id = returns.selectedId();
            Condition selected = (Condition) condition.getSelectedItem();
            if (selected != Condition.DAMAGED || confirm("Damaged Return",
                    "The item will be marked Non-operational. Record return?")) {
                message.setText(id + " returned at " + DateTimes.format(service.returnItem(id, selected)) + ".");
                refresh.run();
            }
        }));

        JPanel overdueActions = new JPanel();
        overdueActions.add(button("Refresh", refresh));
        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Checkout", pickups.panel(checkoutActions));
        tabs.addTab("Return", returns.panel(returnActions));
        tabs.addTab("Overdue", overdue.panel(overdueActions));
        tabs.addChangeListener(event -> run(refresh));
        run(refresh);
        return tabs;
    }

    /**
     * Builds the maintenance list and controls.
     * @param equipment the items offered in the picker
     * @return the maintenance panel
     */
    private JPanel maintenancePanel(List<Equipment> equipment) {
        Grid records = new Grid("Record", "Equipment", "Reason", "Started");
        JComboBox<String> items = new JComboBox<>(equipment.stream()
                .map(CirculationDialog::itemLabel).toArray(String[]::new));
        JTextField reason = new JTextField(20);
        Action refresh = () -> {
            var open = service.openMaintenance();
            records.clear();
            for (var record : open) {
                records.add(record.id(), record.equipmentId(), record.reason(), record.startedAt());
            }
        };

        JPanel actions = new JPanel();
        actions.add(items);
        actions.add(new JLabel("Reason"));
        actions.add(reason);
        actions.add(button("Open Maintenance", () -> {
            int index = items.getSelectedIndex();
            if (index < 0 || reason.getText().isBlank()) {
                throw new IllegalArgumentException("Select an item and enter a maintenance reason.");
            }
            Equipment item = equipment.get(index);
            List<Reservation> affected = service.affectedReservations(item.getId());
            Grid review = new Grid("Reservation", "Borrower", "Start");
            for (Reservation r : affected) {
                review.add(r.getId(), r.getBorrower().getUsername(), DateTimes.format(r.getStart()));
            }
            JPanel confirmation = review.panel(new JPanel());
            confirmation.setPreferredSize(new Dimension(560, 190));
            confirmation.add(new JLabel(affected.isEmpty() ? "No active reservations for " + item.getId() + "."
                    : "Active reservations stay in place. Checkout is blocked during maintenance."),
                    BorderLayout.NORTH);
            if (confirm("Confirm Maintenance", confirmation)) {
                service.openMaintenance(item.getId(), reason.getText(),
                        affected.stream().map(Reservation::getId).toList());
                reason.setText("");
                message.setText("Maintenance opened for " + item.getId() + ".");
                refresh.run();
            }
        }));
        JPanel closeActions = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.RIGHT));
        closeActions.add(button("Close Selected", () -> {
            service.closeMaintenance(Long.parseLong(records.selectedId()));
            message.setText("Maintenance closed.");
            refresh.run();
        }));
        run(refresh);
        JPanel panel = records.panel(actions);
        panel.add(closeActions, BorderLayout.SOUTH);
        return panel;
    }

    /**
     * Asks the administrator to confirm an operation.
     * @param title the confirmation title
     * @param content the message or panel to show
     * @return true if the administrator confirms
     */
    private boolean confirm(String title, Object content) {
        return JOptionPane.showConfirmDialog(this, content, title,
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.QUESTION_MESSAGE) == JOptionPane.OK_OPTION;
    }

    /**
     * Creates a button that runs the supplied action.
     * @param label the button text
     * @param action the operation to run
     * @return the configured button
     */
    private JButton button(String label, Action action) {
        JButton button = new JButton(label);
        button.addActionListener(event -> run(action));
        return button;
    }

    /**
     * Runs an action and displays any operation error.
     * @param action the operation to run
     */
    private void run(Action action) {
        try {
            action.run();
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, e.getMessage(), getTitle(), JOptionPane.ERROR_MESSAGE);
        }
    }

    /**
     * Formats an equipment option for display.
     * @param item the equipment to display
     * @return the ID and name
     */
    private static String itemLabel(Equipment item) {
        return item.getId() + " " + item.getName();
    }

    /** An administrator UI action that can report an operation failure. */
    @FunctionalInterface
    private interface Action {
        /**
         * Performs the UI action.
         * @throws Exception if the operation fails
         */
        void run() throws Exception;
    }

    /** A read-only table with single-row selection. */
    private static final class Grid {
        /** Holds the displayed rows. */
        private final DefaultTableModel model;
        /** Displays and sorts the rows. */
        private final JTable table;

        /**
         * Creates the table with the supplied headings.
         * @param columns the column headings in display order
         */
        Grid(String... columns) {
            model = new DefaultTableModel(columns, 0) {
                @Override
                public boolean isCellEditable(int row, int column) {
                    return false;
                }
            };
            table = new JTable(model);
            table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
            table.setAutoCreateRowSorter(true);
        }

        /**
         * Appends a row to the table.
         * @param values the cells in column order
         */
        void add(Object... values) {
            model.addRow(values);
        }

        /** Removes all displayed rows. */
        void clear() {
            model.setRowCount(0);
        }

        /**
         * Reads the ID from the selected row.
         * @return the value in the first column of the selected row
         * @throws IllegalArgumentException if no row is selected
         */
        String selectedId() {
            int row = table.getSelectedRow();
            if (row < 0) {
                throw new IllegalArgumentException("Select a row first.");
            }
            return model.getValueAt(table.convertRowIndexToModel(row), 0).toString();
        }

        /**
         * Places action controls above the scrollable table.
         * @param actions the controls to display
         * @return the assembled panel
         */
        JPanel panel(JPanel actions) {
            JPanel panel = new JPanel(new BorderLayout());
            panel.add(actions, BorderLayout.NORTH);
            panel.add(new JScrollPane(table), BorderLayout.CENTER);
            return panel;
        }
    }
}
