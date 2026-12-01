package equipmentReservation.view;

import equipmentReservation.model.Condition;
import equipmentReservation.model.Equipment;
import equipmentReservation.model.OperationalStatus;
import equipmentReservation.model.admin.EquipmentService;
import java.awt.BorderLayout;
import java.awt.GridLayout;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;

/** Lets an administrator add, edit, and return equipment to service. */
public final class EquipmentManagementDialog extends JDialog {

    /** Handles equipment reads and updates. */
    private final EquipmentService service;
    /** Holds the rows displayed in the list. */
    private final DefaultListModel<ItemRow> rows = new DefaultListModel<>();
    /** Displays the selectable equipment rows. */
    private final JList<ItemRow> items = new JList<>(rows);

    /**
     * Creates the equipment management dialog.
     *
     * @param owner the catalog window
     * @param service the administrator equipment service
     */
    public EquipmentManagementDialog(JFrame owner, EquipmentService service) {
        super(owner, "Equipment Management", true);
        this.service = service;
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        items.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        add(new JScrollPane(items), BorderLayout.CENTER);

        JButton add = new JButton("Add");
        JButton edit = new JButton("Edit");
        JButton restore = new JButton("Return to Service");
        JButton close = new JButton("Close");

        add.addActionListener(event -> editEquipment(null));
        edit.addActionListener(event -> editEquipment(items.getSelectedValue().item()));
        restore.addActionListener(event -> returnToService(items.getSelectedValue().item()));
        close.addActionListener(event -> dispose());

        edit.setEnabled(false);
        restore.setEnabled(false);
        items.addListSelectionListener(event -> {
            ItemRow selected = items.getSelectedValue();
            edit.setEnabled(selected != null);
            restore.setEnabled(selected != null && !selected.item().isOperational());
        });

        JPanel actions = new JPanel();
        actions.add(add);
        actions.add(edit);
        actions.add(restore);
        actions.add(close);
        add(actions, BorderLayout.SOUTH);
        setSize(680, 420);
        refresh();
    }

    /** Reloads the equipment list from the database. */
    private void refresh() {
        try {
            var equipment = service.listEquipment();
            rows.clear();
            equipment.forEach(item -> rows.addElement(new ItemRow(item)));
        } catch (Exception error) {
            showError(error);
        }
    }

    /**
     * Opens the form and saves the submitted item.
     *
     * @param existing the selected item, or null when adding equipment
     */
    private void editEquipment(Equipment existing) {
        boolean adding = existing == null;
        JTextField id = new JTextField(adding ? "" : existing.getId());
        id.setEditable(adding);
        JTextField name = new JTextField(adding ? "" : existing.getName());
        JTextField category = new JTextField(adding ? "" : existing.getCategory());
        JTextField description = new JTextField(adding ? "" : existing.getDescription());
        JComboBox<Condition> condition = new JComboBox<>(Condition.values());
        JComboBox<OperationalStatus> status = new JComboBox<>(OperationalStatus.values());

        if (!adding) {
            condition.setSelectedItem(existing.getCondition());
            status.setSelectedItem(existing.getOperationalStatus());
            if (!existing.isOperational()) {
                status.setEnabled(false);
            }
        }

        JPanel form = new JPanel(new GridLayout(0, 2, 8, 8));
        form.add(new JLabel("ID"));
        form.add(id);
        form.add(new JLabel("Name"));
        form.add(name);
        form.add(new JLabel("Category"));
        form.add(category);
        form.add(new JLabel("Description"));
        form.add(description);
        form.add(new JLabel("Condition"));
        form.add(condition);
        form.add(new JLabel("Status"));
        form.add(status);

        String title = adding ? "Add Equipment" : "Edit Equipment";
        while (JOptionPane.showConfirmDialog(this, form, title,
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION) {
            try {
                Equipment item = new Equipment(id.getText(), name.getText(),
                        category.getText(), description.getText(),
                        (Condition) condition.getSelectedItem(),
                        (OperationalStatus) status.getSelectedItem());
                if (adding) {
                    service.addEquipment(item);
                } else {
                    service.updateEquipment(item);
                }
                refresh();
                return;
            } catch (Exception error) {
                showError(error);
            }
        }
    }

    /**
     * Confirms the item is fit for use and records its restored condition.
     *
     * @param item the selected non-operational item
     */
    private void returnToService(Equipment item) {
        Condition condition = (Condition) JOptionPane.showInputDialog(
                this, "Confirm " + item.getName() + " is fit for use. Select its condition.",
                "Return to Service", JOptionPane.QUESTION_MESSAGE, null,
                new Condition[] {Condition.GOOD, Condition.FAIR}, Condition.GOOD);
        if (condition == null) {
            return;
        }

        try {
            service.returnToService(item.getId(), condition);
            refresh();
        } catch (Exception error) {
            showError(error);
        }
    }

    /**
     * Shows why an equipment operation failed.
     *
     * @param error the operation failure
     */
    private void showError(Exception error) {
        JOptionPane.showMessageDialog(this, error.getMessage(),
                "Equipment Management", JOptionPane.ERROR_MESSAGE);
    }

    /**
     * Formats one item for the equipment list.
     * @param item the equipment shown in the row
     */
    private record ItemRow(Equipment item) {
        /** @return the item label shown in the list */
        @Override
        public String toString() {
            return item.getId() + "  |  " + item.getName() + "  |  "
                    + item.getCategory() + "  |  " + item.getCondition() + "  |  "
                    + (item.isOperational() ? "Operational" : "Non-operational");
        }
    }
}
