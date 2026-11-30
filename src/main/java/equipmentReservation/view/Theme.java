package equipmentReservation.view;

import java.awt.Color;
import java.awt.Font;
import javax.swing.UIManager;
import javax.swing.UnsupportedLookAndFeelException;
import javax.swing.plaf.FontUIResource;

/**
 * The application's look: Java's built-in Nimbus look and feel in the
 * project's brand blue, with a slightly larger font and shaded table rows.
 * Uses only what ships with Java, so nothing extra has to be installed
 * (NFR-09).
 */
public final class Theme {

    /** Brand blue, the dark blue used in the SRS tables. */
    static final Color BRAND = new Color(0x1F, 0x4E, 0x79);

    /** Lighter brand blue for secondary text on the header band. */
    static final Color BRAND_LIGHT = new Color(0xC9, 0xDA, 0xEA);

    /** Green for positive states such as "Operational". */
    static final Color GOOD = new Color(0x1E, 0x7B, 0x3A);

    /** Red for negative states such as "Non-operational". */
    static final Color BAD = new Color(0xB0, 0x1E, 0x2B);

    /** Default font size in points. */
    private static final int FONT_SIZE = 13;

    /** Not instantiable. */
    private Theme() {
    }

    /**
     * Switches to Nimbus in the brand colours. Must be called before the
     * first window is created. If Nimbus is not available, the default look
     * is kept and the application still works.
     */
    public static void install() {
        try {
            for (UIManager.LookAndFeelInfo info : UIManager.getInstalledLookAndFeels()) {
                if ("Nimbus".equals(info.getName())) {
                    UIManager.put("nimbusBase", BRAND);
                    UIManager.put("nimbusFocus", new Color(0x4A, 0x86, 0xC5));
                    UIManager.put("nimbusSelectionBackground", new Color(0x2E, 0x6D, 0xA4));
                    UIManager.put("control", new Color(0xF4, 0xF6, 0xF9));
                    UIManager.setLookAndFeel(info.getClassName());
                    UIManager.getLookAndFeelDefaults().put("defaultFont",
                            new FontUIResource(Font.SANS_SERIF, Font.PLAIN, FONT_SIZE));
                    UIManager.getLookAndFeelDefaults().put("Table.alternateRowColor",
                            new Color(0xEE, 0xF3, 0xF8));
                    return;
                }
            }
        } catch (ReflectiveOperationException | UnsupportedLookAndFeelException e) {
            // keep the default look; the application works the same
        }
    }
}
