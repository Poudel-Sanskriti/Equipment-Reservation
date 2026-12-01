package equipmentReservation.view;

import equipmentReservation.controller.Controller;
import equipmentReservation.model.Equipment;
import equipmentReservation.model.ModelEvent;
import equipmentReservation.model.ReservationSystem;
import equipmentReservation.util.DateTimes;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;

/**
 * Reservation form (SRS Figure 3, FR-08, FR-14): the chosen item, start and
 * end fields, and the reason in a red box when the request is rejected.
 */
public class ReserveDialog extends JFrameView {

    /** Serialization version (required because JFrame is serializable). */
    private static final long serialVersionUID = 1L;

    /** The item being reserved. */
    private final transient Equipment item;

    /** Start field. */
    private final JTextField start = new JTextField(16);

    /** End field. */
    private final JTextField end = new JTextField(16);

    /** Error message box. */
    private final JLabel message = Ui.messageBox(300);

    /**
     * Builds the form for one item.
     *
     * @param model         the reservation system
     * @param controller    handles "confirm" and "cancel"
     * @param item          the item to reserve
     * @param suggestedStart text pre-filled in the Start field
     * @param suggestedEnd   text pre-filled in the End field
     */
    public ReserveDialog(ReservationSystem model, Controller controller, Equipment item,
                         String suggestedStart, String suggestedEnd) {
        super(model, controller);
        this.item = item;
        setTitle("Reserve Equipment");
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        start.setText(suggestedStart);
        end.setText(suggestedEnd);

        JPanel form = new JPanel(new GridBagLayout());
        form.setBorder(BorderFactory.createEmptyBorder(16, 22, 6, 22));
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(6, 6, 6, 6);
        c.anchor = GridBagConstraints.WEST;
        c.gridx = 0;
        c.gridy = 0;
        form.add(new JLabel("Item"), c);
        c.gridy = 1;
        form.add(new JLabel("Start"), c);
        c.gridy = 2;
        form.add(new JLabel("End"), c);
        c.gridx = 1;
        c.gridy = 0;
        JLabel itemLabel = new JLabel(item.getId() + " - " + item.getName());
        itemLabel.setFont(itemLabel.getFont().deriveFont(Font.BOLD));
        form.add(itemLabel, c);
        c.gridy = 1;
        form.add(start, c);
        c.gridy = 2;
        form.add(end, c);
        c.gridy = 3;
        JPanel quick = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        String[][] durations = {{"+1 h", "plus1h"}, {"+2 h", "plus2h"}, {"+4 h", "plus4h"}, {"+1 day", "plus1d"}};
        for (String[] d : durations) {
            JButton b = new JButton(d[0]);
            b.setMargin(new Insets(1, 6, 1, 6));
            b.setToolTipText("Add " + d[0].substring(1) + " to End");
            b.addActionListener(e -> send(d[1]));
            quick.add(b);
        }
        JButton reset = new JButton("Reset");
        reset.setMargin(new Insets(1, 6, 1, 6));
        reset.setToolTipText("Set End back to Start + 2 h");
        reset.addActionListener(e -> send("resetEnd"));
        quick.add(reset);
        form.add(quick, c);
        c.gridy = 4;
        JLabel hint = new JLabel("Each click adds to End.  Format: " + DateTimes.PATTERN);
        hint.setFont(hint.getFont().deriveFont(Font.ITALIC, hint.getFont().getSize2D() - 1));
        form.add(hint, c);

        JButton cancel = new JButton("Cancel");
        JButton confirm = new JButton("Confirm Reservation");
        cancel.addActionListener(e -> send("cancel"));
        confirm.addActionListener(e -> send("confirm"));
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttons.add(cancel);
        buttons.add(confirm);

        JPanel bottom = new JPanel(new BorderLayout(0, 6));
        bottom.setBorder(BorderFactory.createEmptyBorder(0, 22, 16, 22));
        bottom.add(message, BorderLayout.NORTH);
        bottom.add(buttons, BorderLayout.SOUTH);

        getContentPane().add(Ui.band("Reserve Equipment", item.getCategory() + " · " + Ui.pretty(item.getCondition()) + " condition"), BorderLayout.NORTH);
        getContentPane().add(form, BorderLayout.CENTER);
        getContentPane().add(bottom, BorderLayout.SOUTH);
        getRootPane().setDefaultButton(confirm);
        pack();
        setResizable(false);
    }

    /**
     * Returns the item being reserved.
     *
     * @return the item
     */
    public Equipment getItem() {
        return item;
    }

    /**
     * Returns the typed start.
     *
     * @return the start text
     */
    public String getStartText() {
        return start.getText();
    }

    /**
     * Returns the typed end.
     *
     * @return the end text
     */
    public String getEndText() {
        return end.getText();
    }

    /**
     * Replaces the text in the End field.
     *
     * @param text the new end time
     */
    public void setEndText(String text) {
        end.setText(text);
    }

    /**
     * Hides the error message and removes any red field marks.
     */
    public void clearError() {
        Ui.markField(start, false);
        Ui.markField(end, false);
        Ui.clear(message);
    }

    /**
     * Shows an error about one field: marks that field red and shows the
     * reason (NFR-04). Valid entries are kept.
     *
     * @param field   "start" or "end"
     * @param text    the reason
     */
    public void showFieldError(String field, String text) {
        Ui.markField(start, "start".equals(field));
        Ui.markField(end, "end".equals(field));
        Ui.showError(message, text);
    }

    /**
     * Shows an error that is not about one field, such as a conflict (FR-14).
     *
     * @param text the reason
     */
    public void showError(String text) {
        Ui.markField(start, false);
        Ui.markField(end, false);
        Ui.showError(message, text);
    }

    /**
     * Nothing to refresh: the form closes after a successful reservation.
     *
     * @param e the change event
     */
    @Override
    public void modelChanged(ModelEvent e) {
        // the form closes itself after a successful reservation
    }
}
