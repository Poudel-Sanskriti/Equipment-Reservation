package acceptance;

import equipmentReservation.controller.AppNavigator;
import equipmentReservation.model.Condition;
import equipmentReservation.model.Reservation;
import equipmentReservation.model.ReservationSystem;
import equipmentReservation.model.Session;
import equipmentReservation.model.admin.CirculationService;
import equipmentReservation.model.persistence.Database;
import equipmentReservation.model.persistence.SampleDataSeeder;
import equipmentReservation.model.persistence.SqliteAdminStore;
import equipmentReservation.model.persistence.UserRepository;
import equipmentReservation.view.Theme;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dialog;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.Window;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;
import javax.imageio.ImageIO;
import javax.swing.AbstractButton;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPasswordField;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.text.JTextComponent;

/**
 * Runs the acceptance tests (SRS section 7) through the real Swing windows and
 * writes one report per test case with a screenshot of every window and pop-up.
 *
 * <p>Each test case starts the application on a fresh demo database, the same way
 * {@code Main} does, then clicks buttons and types into fields like a user. After
 * every step it saves a screenshot of all open windows and records the text the
 * screen actually shows. A step passes when that text contains the expected
 * result. The application's clock is set by this program, so the dates are the
 * same on every computer; it is moved forward only where a step says so.
 *
 * <p>Run: {@code ./gradlew acceptance} (macOS) or {@code gradlew.bat acceptance}
 * (Windows). Output: {@code docs/acceptance/<platform>/}.
 */
public final class AcceptanceRun {

    /** The clock time every test case starts at. */
    static final LocalDateTime T0 = LocalDateTime.of(2026, 12, 7, 8, 30);

    /** Short pause that lets Swing finish painting after an action. */
    private static final int SETTLE_MS = 450;

    /** Folder for this platform's reports. */
    private static Path outDir;

    /** Folder for this platform's screenshots. */
    private static Path shotDir;

    /** Folder for the test databases. */
    private static Path dbDir;

    /** Results of every test case, for the summary. */
    private static final List<String[]> SUMMARY = new ArrayList<>();

    /** The test case being run. */
    private static Case current;

    private AcceptanceRun() {
    }

    // ---------------------------------------------------------------- clock and app

    /** A clock the test moves forward. */
    static final class MovableClock extends Clock {
        private Instant now;

        MovableClock(LocalDateTime time) {
            set(time);
        }

        void set(LocalDateTime time) {
            now = time.atZone(ZoneId.systemDefault()).toInstant();
        }

        @Override
        public ZoneId getZone() {
            return ZoneId.systemDefault();
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }

    /** One running copy of the application, started the way {@code Main} starts it. */
    static final class App {
        final Database db;
        final Session session;
        final ReservationSystem system;
        final AppNavigator nav;

        App(Path file, MovableClock clock) throws Exception {
            db = new Database(file.toString());
            db.createSchema();
            new SampleDataSeeder(db).seedIfEmpty();
            session = new Session(new UserRepository(db));
            system = new ReservationSystem(db, session, clock);
            system.expireOverdue(); // startup sweep, as in Main (FR-38)
            nav = new AppNavigator(session, system, clock, db);
            on(() -> {
                Theme.install();
                nav.showLogin();
            });
        }

        /** Closes every window of this copy, like quitting the application. */
        void close() throws Exception {
            system.stopExpirationTimer();
            on(() -> {
                for (Window w : Window.getWindows()) {
                    w.dispose();
                }
            });
        }
    }

    // ---------------------------------------------------------------- reports

    /** One acceptance test case and its rows. */
    static final class Case {
        final String id;
        final String title;
        final String requirements;
        final List<String> preconditions = new ArrayList<>();
        final List<String[]> rows = new ArrayList<>();
        boolean passed = true;
        int step;

        Case(String id, String title, String requirements) {
            this.id = id;
            this.title = title;
            this.requirements = requirements;
        }
    }

    /** What a step found on screen and whether it is right. */
    record Outcome(String actual, boolean pass) {
    }

    /**
     * Performs one step, takes the screenshot and records the result.
     *
     * @param action   what the user does
     * @param expected what the SRS says should happen
     * @param doIt     the action
     * @param check    reads the screen after the action
     */
    static void step(String action, String expected, Act doIt, Supplier<Outcome> check) throws Exception {
        current.step++;
        String shot = String.format("%s-%02d.png", current.id, current.step);
        Outcome outcome;
        try {
            if (doIt != null) {
                doIt.run();
            }
            settle();
            outcome = check.get();
        } catch (Exception | AssertionError e) {
            outcome = new Outcome("Error: " + e, false);
        }
        screenshot(shotDir.resolve(shot));
        current.passed &= outcome.pass();
        current.rows.add(new String[] {String.valueOf(current.step), action, expected,
            outcome.actual(), outcome.pass() ? "PASS" : "FAIL", "[" + shot + "](screenshots/" + shot + ")"});
        System.out.printf("  %s step %d: %s%n", current.id, current.step, outcome.pass() ? "PASS" : "FAIL  " + outcome.actual());
    }

    /** An action that may throw. */
    @FunctionalInterface
    interface Act {
        void run() throws Exception;
    }

    /** Writes the report of the current test case. */
    static void writeCase() throws IOException {
        StringBuilder md = new StringBuilder();
        md.append("# ").append(current.id).append(" ").append(current.title).append("\n\n");
        md.append("**Requirements:** ").append(current.requirements).append("  \n");
        md.append("**Result:** ").append(current.passed ? "PASS" : "FAIL").append("  \n");
        md.append(environment()).append("\n\n");
        md.append("## Preconditions\n\n");
        md.append("- Fresh database with the demo data (24 items; accounts admin1, jsmith, mlee).\n");
        md.append("- Clock set by the test program to ").append(fmt(T0)).append("; it moves only where a step says so.\n");
        md.append("- Pickup window 30 minutes unless a step changes it.\n");
        for (String p : current.preconditions) {
            md.append("- ").append(p).append("\n");
        }
        md.append("\n## Steps\n\n| Step | Action | Expected | Actual | Result | Screenshot |\n|---|---|---|---|---|---|\n");
        for (String[] r : current.rows) {
            md.append("|");
            for (String cell : r) {
                md.append(" ").append(cell.replace("|", "\\|").replace("\n", " ")).append(" |");
            }
            md.append("\n");
        }
        String file = current.id + "-" + current.title.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-")
                .replaceAll("-$", "") + ".md";
        Files.writeString(outDir.resolve(file), md.toString());
        SUMMARY.add(new String[] {current.id, current.title, current.requirements,
            current.passed ? "PASS" : "FAIL", "[" + file + "](" + file + ")"});
    }

    /** Describes the computer and Java version, for every report. */
    static String environment() {
        return "**Platform:** " + System.getProperty("os.name") + " " + System.getProperty("os.version")
                + " · Java " + System.getProperty("java.version") + "  \n**Tester:** "
                + System.getProperty("user.name") + " (run by the acceptance test program) · **Date:** "
                + LocalDate.now();
    }

    // ---------------------------------------------------------------- Swing helpers

    /** Runs code on the Swing thread and waits for it. */
    static void on(Act code) throws Exception {
        Exception[] failure = new Exception[1];
        SwingUtilities.invokeAndWait(() -> {
            try {
                code.run();
            } catch (Exception e) {
                failure[0] = e;
            }
        });
        if (failure[0] != null) {
            throw failure[0];
        }
    }

    /** Runs code on the Swing thread without waiting, for actions that open a modal window. */
    static void later(Runnable code) throws Exception {
        SwingUtilities.invokeLater(code);
        settle();
    }

    /** Waits for Swing to finish what is queued and to repaint. */
    static void settle() throws Exception {
        Thread.sleep(SETTLE_MS);
        SwingUtilities.invokeAndWait(() -> { });
        Thread.sleep(100);
    }

    /** The windows on screen, owners before the windows they own. */
    static List<Window> showing() {
        List<Window> list = new ArrayList<>();
        for (Window w : Window.getWindows()) {
            if (w.isShowing()) {
                list.add(w);
            }
        }
        list.sort((a, b) -> Integer.compare(depth(a), depth(b)));
        return list;
    }

    private static int depth(Window w) {
        int d = 0;
        for (Window o = w.getOwner(); o != null; o = o.getOwner()) {
            d++;
        }
        return d + (w instanceof Dialog ? 1 : 0);
    }

    /** The title of a window. */
    static String title(Window w) {
        return w instanceof JFrame f ? f.getTitle() : w instanceof Dialog d ? d.getTitle() : "";
    }

    /** Waits for a window whose title contains the text. */
    static Window window(String titlePart) throws Exception {
        for (int i = 0; i < 40; i++) {
            for (Window w : showing()) {
                if (title(w).contains(titlePart)) {
                    return w;
                }
            }
            Thread.sleep(100);
        }
        throw new AssertionError("No window titled \"" + titlePart + "\" is open");
    }

    /** The front window: the last dialog opened, or the main window. */
    static Window front() {
        List<Window> list = showing();
        return list.get(list.size() - 1);
    }

    /** Finds the components of one type inside a window, in screen order. */
    static <T extends Component> List<T> all(Container c, Class<T> type) {
        List<T> found = new ArrayList<>();
        collect(c, type, found);
        return found;
    }

    private static <T extends Component> void collect(Component c, Class<T> type, List<T> out) {
        if (type.isInstance(c) && c.isShowing()) {
            out.add(type.cast(c));
        }
        if (c instanceof Container k) {
            for (Component child : k.getComponents()) {
                collect(child, type, out);
            }
        }
    }

    /** Clicks a button by its label, in the front window unless another is given. */
    static void click(String label) throws Exception {
        click(front(), label);
    }

    static void click(Window w, String label) throws Exception {
        AbstractButton button = all(w, AbstractButton.class).stream()
                .filter(b -> label.equals(b.getText())).findFirst()
                .orElseThrow(() -> new AssertionError("No \"" + label + "\" button in " + title(w)));
        if (!button.isEnabled()) {
            throw new AssertionError("\"" + label + "\" is disabled");
        }
        later(button::doClick);
    }

    /** Types into the n-th text field (not password) of a window. */
    static void type(Window w, int index, String text) throws Exception {
        on(() -> {
            List<JTextField> fields = new ArrayList<>(all(w, JTextField.class));
            fields.removeIf(f -> f instanceof JPasswordField || !f.isEditable() && index < 0);
            fields.get(index).setText(text);
        });
    }

    /** Signs in on the Sign In window. */
    static void signIn(String user, String password) throws Exception {
        Window login = window("Sign In");
        on(() -> {
            all(login, JTextField.class).stream().filter(f -> !(f instanceof JPasswordField))
                    .findFirst().orElseThrow().setText(user);
            all(login, JPasswordField.class).get(0).setText(password);
        });
        click(login, "Sign In");
    }

    /** Selects a choice in the n-th drop-down of a window by its shown text. */
    static void choose(Window w, int index, String shown) throws Exception {
        on(() -> {
            JComboBox<?> box = all(w, JComboBox.class).get(index);
            for (int i = 0; i < box.getItemCount(); i++) {
                Object item = box.getItemAt(i);
                String text = item == null ? "All statuses" : item.toString();
                if (text.equalsIgnoreCase(shown) || text.replace('_', '-').equalsIgnoreCase(shown)) {
                    box.setSelectedIndex(i);
                    return;
                }
            }
            throw new AssertionError("No \"" + shown + "\" in the drop-down");
        });
    }

    /** Selects the table row whose first column is the value. */
    static void selectRow(Window w, String firstColumn) throws Exception {
        on(() -> {
            for (JTable t : all(w, JTable.class)) {
                for (int r = 0; r < t.getRowCount(); r++) {
                    if (firstColumn.equals(String.valueOf(t.getValueAt(r, 0)))) {
                        t.setRowSelectionInterval(r, r);
                        t.scrollRectToVisible(t.getCellRect(r, 0, true));
                        return;
                    }
                }
            }
            throw new AssertionError("No row " + firstColumn + " in " + title(w));
        });
    }

    /** Selects the list entry that starts with the text. */
    static void selectListItem(Window w, String start) throws Exception {
        on(() -> {
            JList<?> list = all(w, JList.class).get(0);
            for (int i = 0; i < list.getModel().getSize(); i++) {
                if (String.valueOf(list.getModel().getElementAt(i)).startsWith(start)) {
                    list.setSelectedIndex(i);
                    list.ensureIndexIsVisible(i);
                    return;
                }
            }
            throw new AssertionError("No list entry " + start);
        });
    }

    /** Switches a tab by its title. */
    static void tab(Window w, String name) throws Exception {
        on(() -> {
            JTabbedPane tabs = all(w, JTabbedPane.class).get(0);
            tabs.setSelectedIndex(tabs.indexOfTab(name));
        });
    }

    /** All text a window shows: labels, buttons, table rows and field contents. */
    static List<String> texts(Window w) {
        List<String> out = new ArrayList<>();
        for (JLabel l : all(w, JLabel.class)) {
            add(out, l.getText());
        }
        for (JTable t : all(w, JTable.class)) {
            for (int r = 0; r < t.getRowCount(); r++) {
                StringBuilder row = new StringBuilder();
                for (int c = 0; c < t.getColumnCount(); c++) {
                    row.append(c == 0 ? "" : " · ").append(t.getValueAt(r, c));
                }
                out.add(row.toString());
            }
        }
        for (JTextComponent f : all(w, JTextComponent.class)) {
            add(out, f.getText());
        }
        for (AbstractButton b : all(w, AbstractButton.class)) {
            add(out, b.getText());
        }
        for (JList<?> l : all(w, JList.class)) {
            for (int i = 0; i < l.getModel().getSize(); i++) {
                add(out, String.valueOf(l.getModel().getElementAt(i)));
            }
        }
        return out;
    }

    private static void add(List<String> out, String text) {
        if (text != null) {
            String plain = text.replaceAll("<[^>]+>", "").replace("&nbsp;", " ").replace("&amp;", "&")
                    .replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").trim();
            if (!plain.isEmpty()) {
                out.add(plain);
            }
        }
    }

    /** Passes when any open window shows text containing every part. */
    static Supplier<Outcome> shows(String... parts) {
        return () -> {
            for (Window w : showing()) {
                for (String t : texts(w)) {
                    boolean all = true;
                    for (String p : parts) {
                        all &= t.contains(p);
                    }
                    if (all) {
                        return new Outcome(title(w) + ": " + clip(t), true);
                    }
                }
            }
            return new Outcome("Not shown. Front window \"" + title(front()) + "\" shows: "
                    + clip(String.join(" / ", texts(front()))), false);
        };
    }

    /** Passes when a window with the title is open and shows text containing the part. */
    static Supplier<Outcome> windowShows(String titlePart, String part) {
        return () -> {
            for (Window w : showing()) {
                if (title(w).contains(titlePart)) {
                    for (String t : texts(w)) {
                        if (t.contains(part)) {
                            return new Outcome(title(w) + ": " + clip(t), true);
                        }
                    }
                    return new Outcome(title(w) + " is open but does not show \"" + part + "\"", false);
                }
            }
            return new Outcome("No window titled \"" + titlePart + "\"", false);
        };
    }

    /** Passes when no open window shows the text. */
    static Supplier<Outcome> hides(String text, String whatIsShown) {
        return () -> {
            for (Window w : showing()) {
                for (String t : texts(w)) {
                    if (t.contains(text)) {
                        return new Outcome(title(w) + " shows \"" + clip(t) + "\"", false);
                    }
                }
            }
            return new Outcome(whatIsShown, true);
        };
    }

    /** Combines checks; all must pass. */
    @SafeVarargs
    static Supplier<Outcome> both(Supplier<Outcome>... checks) {
        return () -> {
            StringBuilder actual = new StringBuilder();
            boolean pass = true;
            for (Supplier<Outcome> c : checks) {
                Outcome o = c.get();
                actual.append(actual.length() == 0 ? "" : "; ").append(o.actual());
                pass &= o.pass();
            }
            return new Outcome(actual.toString(), pass);
        };
    }

    /** Passes when the n-th text field of the front window has a red border and keeps its text. */
    static Supplier<Outcome> fieldMarked(String windowTitle, int index, String label) {
        return () -> {
            try {
                Window w = window(windowTitle);
                List<JTextField> fields = new ArrayList<>(all(w, JTextField.class));
                fields.removeIf(f -> f instanceof JPasswordField);
                JTextField f = fields.get(index);
                boolean red = isRed(f);
                return new Outcome(label + " box " + (red ? "marked red" : "not marked") + ", text kept: \""
                        + f.getText() + "\"", red);
            } catch (Exception e) {
                return new Outcome("Error: " + e.getMessage(), false);
            }
        };
    }

    private static boolean isRed(JTextField f) {
        javax.swing.border.Border b = f.getBorder();
        if (b instanceof javax.swing.border.CompoundBorder cb) {
            b = cb.getOutsideBorder();
        }
        if (b instanceof javax.swing.border.LineBorder lb) {
            Color c = lb.getLineColor();
            return c.getRed() > 150 && c.getGreen() < 100 && c.getBlue() < 100;
        }
        return false;
    }

    private static String clip(String s) {
        return s.length() > 220 ? s.substring(0, 217) + "…" : s;
    }

    /** Height of the title bar drawn on windows whose system title bar has no height (for example on Linux). */
    private static final int TITLE_BAR = 24;

    /**
     * Saves one picture of all open windows at their screen positions. The system
     * title bar is not part of what a window paints, so each window gets a plain
     * title bar with its real title; this also keeps a pop-up from looking
     * see-through where its title bar would be.
     */
    static void screenshot(Path file) throws Exception {
        BufferedImage[] img = new BufferedImage[1];
        on(() -> {
            List<Window> ws = showing();
            if (ws.isEmpty()) {
                img[0] = new BufferedImage(10, 10, BufferedImage.TYPE_INT_RGB);
                return;
            }
            Rectangle all = null;
            for (Window w : ws) {
                Rectangle r = outer(w);
                all = all == null ? r : all.union(r);
            }
            int pad = 8;
            img[0] = new BufferedImage(all.width + 2 * pad, all.height + 2 * pad, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = img[0].createGraphics();
            g.setRenderingHint(java.awt.RenderingHints.KEY_TEXT_ANTIALIASING,
                    java.awt.RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setColor(new Color(0xE9ECEF));
            g.fillRect(0, 0, img[0].getWidth(), img[0].getHeight());
            for (Window w : ws) {
                Rectangle o = outer(w);
                Rectangle r = w.getBounds();
                int x = o.x - all.x + pad;
                int y = o.y - all.y + pad;
                int bar = r.y - o.y + w.getInsets().top;
                g.setColor(w.getBackground() == null ? Color.WHITE : w.getBackground());
                g.fillRect(x, y, o.width, o.height);
                g.setColor(new Color(0xD5DBE1));
                g.fillRect(x, y, o.width, bar);
                g.setColor(new Color(0x1E2A36));
                g.setFont(new java.awt.Font(java.awt.Font.SANS_SERIF, java.awt.Font.BOLD, 13));
                java.awt.FontMetrics fm = g.getFontMetrics();
                String t = title(w);
                g.drawString(t, x + Math.max(8, (o.width - fm.stringWidth(t)) / 2), y + (bar + fm.getAscent()) / 2 - 2);
                Graphics2D wg = (Graphics2D) g.create(r.x - all.x + pad, r.y - all.y + pad, r.width, r.height);
                w.paint(wg);
                wg.dispose();
                g.setColor(new Color(0x7A8794));
                g.drawRect(x - 1, y - 1, o.width + 1, o.height + 1);
            }
            g.dispose();
        });
        ImageIO.write(img[0], "png", file.toFile());
    }

    /** A window's area including a title bar, drawn above it if the system gives it none. */
    private static Rectangle outer(Window w) {
        Rectangle r = w.getBounds();
        return w.getInsets().top > 0 ? r : new Rectangle(r.x, r.y - TITLE_BAR, r.width, r.height + TITLE_BAR);
    }

    static String fmt(LocalDateTime t) {
        return t.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));
    }

    // ---------------------------------------------------------------- test cases

    /** Starts a test case on a fresh database. */
    static App begin(String id, String title, String requirements, MovableClock clock) throws Exception {
        current = new Case(id, title, requirements);
        System.out.println(id + " " + title);
        Path db = dbDir.resolve(id + ".db");
        Files.deleteIfExists(db);
        return new App(db, clock);
    }

    /** Creates a reservation through the model, as a precondition. */
    static Reservation reserveAs(App app, String user, String password, String item, LocalDateTime start,
            LocalDateTime end, MovableClock clock) throws Exception {
        Session s = new Session(new UserRepository(app.db));
        s.signIn(user, password);
        Reservation r = new ReservationSystem(app.db, s, clock).reserve(item, start, end);
        current.preconditions.add(user + " has reservation " + r.getId() + " for " + item + " from "
                + fmt(start) + " to " + fmt(end) + " (created by the test program before the steps).");
        return r;
    }

    /** An administrator's circulation service, for preconditions. */
    static CirculationService adminService(App app, MovableClock clock) throws Exception {
        Session s = new Session(new UserRepository(app.db));
        s.signIn("admin1", "admin123");
        return new CirculationService(app.db, s, clock);
    }

    static void at01() throws Exception {
        MovableClock clock = new MovableClock(T0);
        App app = begin("AT-01", "Sign-in and roles", "FR-01, FR-02, NFR-08", clock);
        step("Start the application.", "The Sign In window opens.", null, windowShows("Sign In", "Username"));
        step("Enter jsmith with the wrong password and click Sign In.", "\"Invalid username or password.\" is shown.",
                () -> signIn("jsmith", "wrong"), shows("Invalid username or password."));
        step("Enter jsmith / password1 and click Sign In.",
                "The catalog opens for the borrower, with My Reservations and no administrator buttons.",
                () -> signIn("jsmith", "password1"),
                both(shows("Signed in as jsmith (Borrower)"), shows("My Reservations"),
                        hides("Equipment…", "No administrator buttons")));
        step("Click Sign out.", "The Sign In window opens again.", () -> click("Sign out"),
                windowShows("Sign In", "Username"));
        step("Sign in as admin1 / admin123.",
                "The catalog opens with Equipment…, Checkout & Return…, Maintenance… and Settings…, and no Reserve button.",
                () -> signIn("admin1", "admin123"),
                both(shows("Signed in as admin1 (Admin)"), shows("Checkout & Return…"), shows("Settings…"),
                        hides("Reserve Selected…", "No Reserve button")));
        step("Click Sign out.", "The Sign In window opens; no administrator function is available.",
                () -> click("Sign out"), both(windowShows("Sign In", "Username"),
                        hides("Settings…", "Administrator buttons are gone")));
        writeCase();
        app.close();
    }

    static void at02() throws Exception {
        MovableClock clock = new MovableClock(T0);
        App app = begin("AT-02", "Catalog search and availability", "FR-03, FR-04, FR-05, FR-06, FR-07, FR-16", clock);
        reserveAs(app, "mlee", "password2", "EQ-001", T0.plusDays(1).withHour(10).withMinute(0),
                T0.plusDays(1).withHour(12).withMinute(0), clock);
        step("Sign in as jsmith.", "The catalog shows all 24 items with ID, name, category, condition and status.",
                () -> signIn("jsmith", "password1"), shows("Showing 24 of 24 items"));
        Window cat = window("Equipment Catalog");
        step("Type \"canon\" in Name and click Search.", "Only Canon EOS R50 is listed (case-insensitive, partial).",
                () -> { type(cat, 0, "canon"); click(cat, "Search"); },
                both(shows("Showing 1 of 24 items"), shows("EQ-004", "Canon EOS R50")));
        step("Type \"zzz\" in Name and click Search.", "\"No equipment matches your search.\" is shown.",
                () -> { type(cat, 0, "zzz"); click(cat, "Search"); }, shows("No equipment matches your search."));
        step("Click Clear and choose Category \"Camera\".", "Only cameras are listed.",
                () -> { click(cat, "Clear"); choose(cat, 0, "Camera"); },
                both(shows("Canon EOS R50"), hides("Dell Latitude", "No laptops listed")));
        step("Click Clear, enter Start 2026-12-08 11:00 and End 2026-12-08 13:00, and click Search.",
                "EQ-001 shows Unavailable – reserved from 2026-12-08 10:00 to 2026-12-08 12:00; EQ-005 shows Unavailable – non-operational; free items show Available.",
                () -> { click(cat, "Clear"); type(cat, 1, "2026-12-08 11:00"); type(cat, 2, "2026-12-08 13:00");
                    click(cat, "Search"); },
                both(shows("EQ-001", "Unavailable – reserved from 2026-12-08 10:00 to 2026-12-08 12:00"),
                        shows("EQ-005", "Unavailable – non-operational"), shows("EQ-002", "Available")));
        step("Change Start to 2026-12-08 12:00 (the existing reservation's end) and click Search.",
                "EQ-001 shows Available (an end equal to a start is not an overlap).",
                () -> { type(cat, 1, "2026-12-08 12:00"); click(cat, "Search"); },
                shows("EQ-001", "Dell Latitude 5440", "Available"));
        step("Select EQ-005.", "The details show its condition Damaged, status Non-operational and why it can't be reserved.",
                () -> { click(cat, "Clear"); selectRow(cat, "EQ-005"); }, both(shows("Condition: Damaged"),
                        shows("Can't be reserved")));
        writeCase();
        app.close();
    }

    static void at03() throws Exception {
        MovableClock clock = new MovableClock(T0);
        App app = begin("AT-03", "Reservation rules and conflicts", "FR-08, FR-09, FR-10, FR-11, FR-13, FR-14, NFR-04", clock);
        LocalDateTime d10 = T0.plusDays(1).withHour(10).withMinute(0);
        reserveAs(app, "mlee", "password2", "EQ-004", d10, d10.plusHours(2), clock);
        signIn("jsmith", "password1");
        Window cat = window("Equipment Catalog");
        step("Sign in as jsmith, select EQ-004 Canon EOS R50 and click Reserve Selected….",
                "The Reserve Equipment form opens for EQ-004.",
                () -> { selectRow(cat, "EQ-004"); click(cat, "Reserve Selected…"); }, windowShows("Reserve", "EQ-004"));
        Window form = window("Reserve");
        step("Enter Start 2026-12-07 08:00 (in the past) and End 2026-12-07 10:00, and click Confirm Reservation.",
                "\"Start time cannot be in the past.\" is shown.",
                () -> { type(form, 0, "2026-12-07 08:00"); type(form, 1, "2026-12-07 10:00"); click(form, "Confirm Reservation"); },
                shows("Start time cannot be in the past."));
        step("Enter Start 2026-12-08 12:00 and End 2026-12-08 11:00, and confirm.",
                "\"End time must be later than the start time.\" is shown and End is marked.",
                () -> { type(form, 0, "2026-12-08 12:00"); type(form, 1, "2026-12-08 11:00"); click(form, "Confirm Reservation"); },
                both(shows("End time must be later than the start time."), fieldMarked("Reserve", 1, "End")));
        step("Enter Start \"tomorrow\" and confirm.", "The error names the Start field and the format YYYY-MM-DD HH:mm; Start is marked; the text is kept.",
                () -> { type(form, 0, "tomorrow"); click(form, "Confirm Reservation"); },
                both(shows("Start:", "YYYY-MM-DD HH:mm"), fieldMarked("Reserve", 0, "Start")));
        step("Enter Start 2026-12-08 10:00 and End 2026-12-16 10:00 (8 days), and confirm.",
                "\"A reservation can be at most 7 days long.\" is shown.",
                () -> { type(form, 0, "2026-12-08 10:00"); type(form, 1, "2026-12-16 10:00"); click(form, "Confirm Reservation"); },
                shows("at most 7 days"));
        step("Enter Start 2026-12-08 11:00 and End 2026-12-08 13:00 (overlaps mlee's reservation), and confirm.",
                "The request is rejected: EQ-004 is already reserved from 2026-12-08 10:00 to 2026-12-08 12:00.",
                () -> { type(form, 0, "2026-12-08 11:00"); type(form, 1, "2026-12-08 13:00"); click(form, "Confirm Reservation"); },
                shows("already reserved from 2026-12-08 10:00 to 2026-12-08 12:00"));
        step("Enter Start 2026-12-08 12:00 and End 2026-12-08 14:00 (starts when mlee's ends), and confirm.",
                "The reservation is created with a new ID and shown in the catalog.",
                () -> { type(form, 0, "2026-12-08 12:00"); type(form, 1, "2026-12-08 14:00"); click(form, "Confirm Reservation"); },
                shows("Reservation R-", "created", "EQ-004", "2026-12-08 12:00 to 2026-12-08 14:00"));
        step("Open My Reservations.", "The new reservation is Active with its item, period and pick-up deadline.",
                () -> click(cat, "My Reservations"), shows("EQ-004 Canon EOS R50", "2026-12-08 12:00", "Active"));
        Window mine = window("My Reservations");
        click(mine, "Back to Catalog");
        reserveAs(app, "jsmith", "password1", "EQ-006", d10, d10.plusHours(1), clock);
        reserveAs(app, "jsmith", "password1", "EQ-007", d10, d10.plusHours(1), clock);
        Window cat2 = window("Equipment Catalog");
        step("With 3 active reservations, select EQ-008, click Reserve Selected… and confirm 2026-12-08 10:00 to 12:00.",
                "\"You already have 3 active reservations (the maximum).\" is shown.",
                () -> { selectRow(cat2, "EQ-008"); click(cat2, "Reserve Selected…"); Window f = window("Reserve");
                    type(f, 0, "2026-12-08 10:00"); type(f, 1, "2026-12-08 12:00"); click(f, "Confirm Reservation"); },
                shows("You already have 3 active reservations"));
        later(() -> window2close("Reserve"));
        step("Close the form and select EQ-005 (non-operational).",
                "Reserve Selected… is disabled and the details say why it can't be reserved.",
                () -> selectRow(cat2, "EQ-005"), both(shows("Can't be reserved"), buttonDisabled("Reserve Selected…")));
        writeCase();
        app.close();
    }

    private static void window2close(String titlePart) {
        for (Window w : Window.getWindows()) {
            if (w.isShowing() && title(w).contains(titlePart)) {
                w.dispose();
            }
        }
    }

    static Supplier<Outcome> buttonDisabled(String label) {
        return () -> {
            for (Window w : showing()) {
                for (AbstractButton b : all(w, AbstractButton.class)) {
                    if (label.equals(b.getText())) {
                        return new Outcome(label + (b.isEnabled() ? " is enabled" : " is disabled"), !b.isEnabled());
                    }
                }
            }
            return new Outcome("No " + label + " button", false);
        };
    }

    static void at04() throws Exception {
        MovableClock clock = new MovableClock(T0);
        App first = begin("AT-04", "Concurrent requests", "FR-12, NFR-07", clock);
        current.preconditions.add("Two copies of the application run on the same database file, each with its own "
                + "database connection, like two programs; jsmith uses the first and mlee the second.");
        current.preconditions.add("Exact simultaneity is proven by the JUnit test ConcurrentReservationTest "
                + "(10 threads started together by a CountDownLatch, repeated 50 times: exactly one success every time).");
        App second = new App(dbDir.resolve("AT-04.db"), clock);
        List<Window> logins = new ArrayList<>(showing());
        Window loginA = logins.get(0);
        Window loginB = logins.get(1);
        on(() -> loginB.setLocation(loginA.getX() + loginA.getWidth() + 30, loginA.getY()));
        step("In both copies, sign in (jsmith in the first, mlee in the second), select EQ-010, click Reserve Selected… "
                + "and enter 2026-12-08 10:00 to 2026-12-08 12:00.",
                "Both Reserve Equipment forms are open for EQ-010 with the same period.",
                () -> {
                    signInOn(loginA, "jsmith", "password1");
                    signInOn(loginB, "mlee", "password2");
                    on(() -> first.nav.getCurrent().setLocation(20, 20));
                    on(() -> second.nav.getCurrent().setLocation(first.nav.getCurrent().getX()
                            + first.nav.getCurrent().getWidth() + 30, 20));
                    selectRow(first.nav.getCurrent(), "EQ-010");
                    click(first.nav.getCurrent(), "Reserve Selected…");
                    selectRow(second.nav.getCurrent(), "EQ-010");
                    click(second.nav.getCurrent(), "Reserve Selected…");
                    for (Window f : reserveForms()) {
                        type(f, 0, "2026-12-08 10:00");
                        type(f, 1, "2026-12-08 12:00");
                    }
                },
                () -> new Outcome(reserveForms().size() + " Reserve Equipment forms open", reserveForms().size() == 2));
        step("Click Confirm Reservation in both forms immediately one after the other.",
                "Exactly one reservation is created; the other form shows that EQ-010 is already reserved.",
                () -> {
                    List<Window> forms = reserveForms();
                    AbstractButton a = button(forms.get(0), "Confirm Reservation");
                    AbstractButton b = button(forms.get(1), "Confirm Reservation");
                    SwingUtilities.invokeLater(a::doClick);
                    SwingUtilities.invokeLater(b::doClick);
                    settle();
                },
                () -> {
                    int created = 0;
                    int rejected = 0;
                    for (Window w : showing()) {
                        for (String t : texts(w)) {
                            created += t.contains("created: EQ-010") ? 1 : 0;
                            rejected += t.contains("EQ-010 is already reserved") ? 1 : 0;
                        }
                    }
                    return new Outcome(created + " created, " + rejected + " rejected as already reserved",
                            created == 1 && rejected == 1);
                });
        writeCase();
        second.close();
        first.close();
    }

    private static void signInOn(Window login, String user, String password) throws Exception {
        on(() -> {
            all(login, JTextField.class).stream().filter(f -> !(f instanceof JPasswordField))
                    .findFirst().orElseThrow().setText(user);
            all(login, JPasswordField.class).get(0).setText(password);
        });
        click(login, "Sign In");
    }

    private static List<Window> reserveForms() {
        List<Window> forms = new ArrayList<>();
        for (Window w : showing()) {
            if (title(w).contains("Reserve")) {
                forms.add(w);
            }
        }
        return forms;
    }

    private static AbstractButton button(Window w, String label) {
        return all(w, AbstractButton.class).stream().filter(b -> label.equals(b.getText())).findFirst().orElseThrow();
    }

    static void at05() throws Exception {
        MovableClock clock = new MovableClock(T0);
        App app = begin("AT-05", "Expiration", "FR-15, FR-16, FR-17, FR-38", clock);
        signIn("admin1", "admin123");
        Window cat = window("Equipment Catalog");
        step("Sign in as admin1, click Settings…, enter 0 and click OK.",
                "An error says the pickup window must be between 1 and 1440 minutes.",
                () -> { click(cat, "Settings…"); type(front(), 0, "0"); click(front(), "OK"); },
                shows("Pickup window must be between 1 and 1440 minutes."));
        step("Close the error, enter 1 and click OK.", "\"Pickup window saved.\" is shown (pickup window = 1 minute).",
                () -> { click(front(), "OK"); type(front(), 0, "1"); click(front(), "OK"); },
                shows("Pickup window saved."));
        click(cat, "Sign out");
        LocalDateTime start = T0.withHour(9).withMinute(0);
        signIn("jsmith", "password1");
        Window cat2 = window("Equipment Catalog");
        step("Sign in as jsmith and reserve EQ-009 from 2026-12-07 09:00 to 2026-12-07 11:00.",
                "The reservation is created.",
                () -> { selectRow(cat2, "EQ-009"); click(cat2, "Reserve Selected…"); Window f = window("Reserve");
                    type(f, 0, fmt(start)); type(f, 1, fmt(start.plusHours(2))); click(f, "Confirm Reservation"); },
                shows("created: EQ-009"));
        step("Open My Reservations.", "The reservation is Active, with pick-up by 2026-12-07 09:01 (start + 1 minute).",
                () -> click(cat2, "My Reservations"), shows("EQ-009", "2026-12-07 09:01", "Active"));
        Window mine = window("My Reservations");
        step("Leave the window open. The clock moves to 2026-12-07 09:02 and the application's once-a-minute "
                + "expiration check runs while it is running.",
                "Within a minute, the reservation leaves the Active tab without any click.",
                () -> {
                    clock.set(start.plusMinutes(2));
                    app.system.startExpirationTimer();
                    for (int i = 0; i < 75 && texts(mine).stream().anyMatch(t -> t.contains("EQ-009")); i++) {
                        Thread.sleep(1000);
                    }
                    app.system.stopExpirationTimer();
                },
                hides("EQ-009 TI-84 Plus CE", "EQ-009 is no longer on the Active tab"));
        step("Open the History tab.", "The reservation is listed as Expired.", () -> tab(mine, "History"),
                shows("EQ-009", "Expired"));
        click(mine, "Back to Catalog");
        Window cat3 = window("Equipment Catalog");
        step("Check availability of EQ-009 for 2026-12-07 09:30 to 10:30.",
                "EQ-009 is Available: the expired reservation no longer blocks it.",
                () -> { type(cat3, 1, "2026-12-07 09:30"); type(cat3, 2, "2026-12-07 10:30"); click(cat3, "Search"); },
                shows("EQ-009", "Available"));
        reserveAs(app, "jsmith", "password1", "EQ-011", start.plusHours(1), start.plusHours(2), clock);
        step("Quit the application. The clock moves to 2026-12-07 10:05, after EQ-011's pickup deadline. "
                + "Start the application again on the same database and sign in as jsmith.",
                "At startup the overdue reservation is marked Expired, and History shows it.",
                () -> {
                    app.close();
                    clock.set(start.plusHours(1).plusMinutes(5));
                    App again = new App(dbDir.resolve("AT-05.db"), clock);
                    signIn("jsmith", "password1");
                    click(again.nav.getCurrent(), "My Reservations");
                    tab(window("My Reservations"), "History");
                },
                shows("EQ-011", "Expired"));
        writeCase();
        closeAll();
    }

    static void at06() throws Exception {
        MovableClock clock = new MovableClock(T0);
        App app = begin("AT-06", "Cancellation and history", "FR-18, FR-19", clock);
        LocalDateTime d10 = T0.plusDays(1).withHour(10).withMinute(0);
        Reservation cancelMe = reserveAs(app, "jsmith", "password1", "EQ-001", d10, d10.plusHours(2), clock);
        Reservation done = reserveAs(app, "jsmith", "password1", "EQ-002", T0.withHour(9).withMinute(0),
                T0.withHour(11).withMinute(0), clock);
        reserveAs(app, "mlee", "password2", "EQ-003", d10, d10.plusHours(2), clock);
        clock.set(T0.withHour(9).withMinute(10));
        adminService(app, clock).checkOut(done.getId());
        clock.set(T0.withHour(10).withMinute(40));
        adminService(app, clock).returnItem(done.getId(), Condition.GOOD);
        current.preconditions.add(done.getId() + " was checked out at 2026-12-07 09:10 and returned at 10:40 by admin1; "
                + "the clock is now 2026-12-07 10:40.");
        signIn("jsmith", "password1");
        step("Sign in as jsmith and open My Reservations.", "The Active tab lists " + cancelMe.getId() + " for EQ-001.",
                () -> click(window("Equipment Catalog"), "My Reservations"), shows(cancelMe.getId(), "EQ-001", "Active"));
        Window mine = window("My Reservations");
        step("Click Cancel Selected Reservation without selecting a row.", "\"Select a reservation first.\" is shown.",
                () -> click(mine, "Cancel Selected Reservation"), shows("Select a reservation first."));
        step("Select " + cancelMe.getId() + " and click Cancel Selected Reservation.",
                "A Cancel Reservation pop-up asks for confirmation.",
                () -> { selectRow(mine, cancelMe.getId()); click(mine, "Cancel Selected Reservation"); },
                windowShows("Cancel Reservation", "Cancel " + cancelMe.getId()));
        step("Click No.", "Nothing changes; the reservation is still Active.", () -> click(front(), "No"),
                shows(cancelMe.getId(), "Active"));
        step("Click Cancel Selected Reservation again and click Yes.",
                "\"" + cancelMe.getId() + " cancelled.\" is shown and it leaves the Active tab.",
                () -> { selectRow(mine, cancelMe.getId()); click(mine, "Cancel Selected Reservation"); click(front(), "Yes"); },
                both(shows(cancelMe.getId() + " cancelled."), hides(cancelMe.getId() + " · EQ-001",
                        cancelMe.getId() + " is no longer on the Active tab")));
        step("Open the History tab.",
                "History shows " + cancelMe.getId() + " Cancelled and " + done.getId() + " Completed with checkout 09:10 "
                        + "and return 10:40, and none of mlee's reservations.",
                () -> tab(mine, "History"),
                both(shows(cancelMe.getId(), "Cancelled"), shows(done.getId(), "Completed", "2026-12-07 09:10",
                        "2026-12-07 10:40"), hides("EQ-003 Lenovo", "No other borrower's records")));
        click(mine, "Back to Catalog");
        Window cat = window("Equipment Catalog");
        step("Check availability of EQ-001 for 2026-12-08 10:00 to 12:00.", "EQ-001 is Available again.",
                () -> { type(cat, 1, "2026-12-08 10:00"); type(cat, 2, "2026-12-08 12:00"); click(cat, "Search"); },
                shows("EQ-001", "Available"));
        writeCase();
        app.close();
    }

    static void at07() throws Exception {
        MovableClock clock = new MovableClock(T0);
        App app = begin("AT-07", "Equipment administration", "FR-20, FR-21, FR-22, FR-23", clock);
        signIn("admin1", "admin123");
        Window cat = window("Equipment Catalog");
        step("Sign in as admin1 and click Equipment….", "Equipment Management lists the items.",
                () -> click(cat, "Equipment…"), windowShows("Equipment Management", "EQ-001"));
        Window eq = window("Equipment Management");
        step("Click Add, enter ID EQ-100 and leave Name empty, and click OK.",
                "An error pop-up says \"Name is required.\"",
                () -> { click(eq, "Add"); Window f = window("Add Equipment"); type(f, 0, "EQ-100"); click(f, "OK"); },
                shows("Name is required."));
        step("Click OK on the error.", "The Add Equipment form opens again with EQ-100 still typed, for correction.",
                () -> click(front(), "OK"), windowShows("Add Equipment", "EQ-100"));
        step("Fill in Name Test Tripod, Category Camera, Description Aluminium, Good, Operational; click OK.",
                "The item is saved and listed.",
                () -> { Window f = window("Add Equipment"); type(f, 1, "Test Tripod");
                    type(f, 2, "Camera"); type(f, 3, "Aluminium"); click(f, "OK"); },
                windowShows("Equipment Management", "EQ-100"));
        step("Click Add again with the same ID EQ-100 and all fields filled; click OK.",
                "\"Equipment ID EQ-100 already exists.\" is shown.",
                () -> { click(eq, "Add"); Window f = window("Add Equipment"); type(f, 0, "EQ-100"); type(f, 1, "Copy");
                    type(f, 2, "Camera"); type(f, 3, "x"); click(f, "OK"); },
                shows("Equipment ID EQ-100 already exists."));
        step("Close the error and cancel the form. Select EQ-100 and click Edit.",
                "The Edit form opens; the ID can't be changed.",
                () -> { click(front(), "OK"); click(window("Add Equipment"), "Cancel"); selectListItem(eq, "EQ-100");
                    click(eq, "Edit"); },
                () -> {
                    try {
                        Window f = window("Edit Equipment");
                        JTextField id = all(f, JTextField.class).get(0);
                        return new Outcome("ID field shows " + id.getText() + (id.isEditable() ? " and is editable"
                                : " and is read-only"), !id.isEditable() && id.getText().equals("EQ-100"));
                    } catch (Exception e) {
                        return new Outcome("Error: " + e.getMessage(), false);
                    }
                });
        step("Change the name to Test Tripod Pro and click OK.", "The new name is saved with the same ID.",
                () -> { Window f = window("Edit Equipment"); type(f, 1, "Test Tripod Pro"); click(f, "OK"); },
                windowShows("Equipment Management", "Test Tripod Pro"));
        step("Select EQ-005 Nikon D3500 (non-operational) and click Return to Service.",
                "A Return to Service pop-up asks to confirm it is fit for use and to choose Good or Fair.",
                () -> { selectListItem(eq, "EQ-005"); click(eq, "Return to Service"); },
                windowShows("Return to Service", "fit for use"));
        step("Choose Good and click OK.", "EQ-005 is Operational with condition Good.",
                () -> click(front(), "OK"), shows("EQ-005", "GOOD", "Operational"));
        step("Click Close.", "The catalog shows EQ-005 Operational.", () -> click(eq, "Close"),
                shows("EQ-005", "Nikon D3500", "Operational"));
        writeCase();
        app.close();
    }

    static void at08() throws Exception {
        MovableClock clock = new MovableClock(T0);
        App app = begin("AT-08", "Checkout and return", "FR-24, FR-25, FR-26, FR-27, FR-28, FR-29, FR-30", clock);
        LocalDateTime nine = T0.withHour(9).withMinute(0);
        Reservation r1 = reserveAs(app, "jsmith", "password1", "EQ-001", nine, nine.plusHours(2), clock);
        Reservation r2 = reserveAs(app, "mlee", "password2", "EQ-002", nine, nine.plusHours(1), clock);
        signIn("admin1", "admin123");
        Window cat = window("Equipment Catalog");
        step("Sign in as admin1, click Checkout & Return…, type jsmith and click Find.",
                r1.getId() + " is listed as Active with its pick-up deadline 2026-12-07 09:30.",
                () -> { click(cat, "Checkout & Return…"); Window c = window("Checkout & Return"); type(c, 0, "jsmith");
                    click(c, "Find"); },
                shows(r1.getId(), "jsmith", "2026-12-07 09:30", "Active"));
        Window circ = window("Checkout & Return");
        step("At 08:30, select " + r1.getId() + " and click Check Out Selected.",
                "Rejected: \"Pickup starts at 2026-12-07 09:00.\"",
                () -> { selectRow(circ, r1.getId()); click(circ, "Check Out Selected"); },
                shows("Pickup starts at 2026-12-07 09:00."));
        step("Close the error. The clock moves to 09:05; click Check Out Selected again.",
                r1.getId() + " is checked out at 2026-12-07 09:05.",
                () -> { click(front(), "OK"); clock.set(nine.plusMinutes(5)); selectRow(circ, r1.getId());
                    click(circ, "Check Out Selected"); },
                shows(r1.getId() + " checked out at 2026-12-07 09:05."));
        step("Open the Return tab.", r1.getId() + " is listed as an open checkout with its scheduled end 11:00.",
                () -> tab(circ, "Return"), shows(r1.getId(), "2026-12-07 09:05", "2026-12-07 11:00"));
        step("The clock moves to 11:30. Open the Overdue tab and click Refresh.",
                r1.getId() + " is overdue by 0 h 30 min, with borrower, item and scheduled end.",
                () -> { clock.set(nine.plusHours(2).plusMinutes(30)); tab(circ, "Overdue"); click(circ, "Refresh"); },
                shows(r1.getId(), "jsmith", "2026-12-07 11:00", "0 h 30 min"));
        step("Open the Checkout tab, choose All statuses, type mlee and click Find; select " + r2.getId()
                        + " (pick-up deadline 09:30 has passed) and click Check Out Selected.",
                "Rejected: \"Reservation " + r2.getId() + " has expired.\"",
                () -> { tab(circ, "Checkout"); choose(circ, 0, "All statuses"); type(circ, 0, "mlee"); click(circ, "Find");
                    selectRow(circ, r2.getId()); click(circ, "Check Out Selected"); },
                shows("Reservation " + r2.getId() + " has expired."));
        step("Close the error, open the Return tab, select " + r1.getId() + ", choose Damaged and click Record Return.",
                "A Damaged Return pop-up warns the item will be marked Non-operational.",
                () -> { click(front(), "OK"); tab(circ, "Return"); selectRow(circ, r1.getId()); choose(circ, 0, "Damaged");
                    click(circ, "Record Return"); },
                windowShows("Damaged Return", "Non-operational"));
        step("Click OK.", r1.getId() + " is returned at 2026-12-07 11:30 and leaves the open checkouts.",
                () -> click(front(), "OK"), shows(r1.getId() + " returned at 2026-12-07 11:30."));
        step("Click Close.", "The catalog shows EQ-001 Damaged and Non-operational.", () -> click(circ, "Close"),
                shows("EQ-001", "Damaged", "Non-operational"));
        writeCase();
        app.close();
    }

    static void at09() throws Exception {
        MovableClock clock = new MovableClock(T0);
        App app = begin("AT-09", "Maintenance", "FR-31, FR-32, FR-33, FR-34", clock);
        LocalDateTime nine = T0.withHour(9).withMinute(0);
        Reservation r = reserveAs(app, "jsmith", "password1", "EQ-003", nine, nine.plusHours(2), clock);
        signIn("admin1", "admin123");
        Window cat = window("Equipment Catalog");
        step("Sign in as admin1 and click Maintenance….", "The Maintenance window opens with no open records.",
                () -> click(cat, "Maintenance…"), windowShows("Maintenance", "Reason"));
        Window m = window("Maintenance");
        step("Choose EQ-003 Lenovo ThinkPad T14, type the reason \"Screen flicker\" and click Open Maintenance.",
                "A Confirm Maintenance pop-up lists jsmith's active reservation " + r.getId() + ".",
                () -> { choose(m, 0, "EQ-003 Lenovo ThinkPad T14"); type(m, 0, "Screen flicker"); click(m, "Open Maintenance"); },
                windowShows("Confirm Maintenance", r.getId()));
        step("Click OK.", "\"Maintenance opened for EQ-003.\" is shown and the record is listed with its reason and start time.",
                () -> click(front(), "OK"), both(shows("Maintenance opened for EQ-003."), shows("EQ-003", "Screen flicker")));
        step("Click Open Maintenance again for EQ-003 and click OK.", "Rejected: EQ-003 is under maintenance.",
                () -> { type(m, 0, "Again"); click(m, "Open Maintenance"); click(front(), "OK"); },
                shows("EQ-003 is under maintenance."));
        later(() -> { });
        step("Close the error and the window, then sign in as jsmith.",
                "The catalog shows EQ-003 Unavailable – under maintenance, and " + r.getId() + " is still Active.",
                () -> { click(front(), "OK"); click(m, "Close"); click(window("Equipment Catalog"), "Sign out");
                    signIn("jsmith", "password1"); },
                shows("EQ-003", "Unavailable – under maintenance"));
        Window cat2 = window("Equipment Catalog");
        step("Select EQ-003.", "Reserve Selected… is disabled and the details say it is under maintenance.",
                () -> selectRow(cat2, "EQ-003"), both(shows("Can't be reserved", "under maintenance"),
                        buttonDisabled("Reserve Selected…")));
        step("Open My Reservations.", r.getId() + " is still Active (maintenance keeps reservations).",
                () -> click(cat2, "My Reservations"), shows(r.getId(), "Active"));
        click(window("My Reservations"), "Sign out");
        signIn("admin1", "admin123");
        clock.set(nine.plusMinutes(5));
        step("Sign in as admin1. The clock moves to 09:05. In Checkout & Return, find " + r.getId()
                + " and click Check Out Selected.", "Rejected: the item must be out of maintenance.",
                () -> { click(window("Equipment Catalog"), "Checkout & Return…"); Window c = window("Checkout & Return");
                    type(c, 0, "jsmith"); click(c, "Find"); selectRow(c, r.getId()); click(c, "Check Out Selected"); },
                shows("The item must be operational, out of maintenance, and available."));
        step("Close the error and the window. Click Maintenance…, select the EQ-003 record and click Close Selected.",
                "\"Maintenance closed.\" is shown and the record leaves the list.",
                () -> { click(front(), "OK"); click(window("Checkout & Return"), "Close");
                    click(window("Equipment Catalog"), "Maintenance…"); Window mm = window("Maintenance");
                    selectRowContaining(mm, "EQ-003"); click(mm, "Close Selected"); },
                shows("Maintenance closed."));
        step("Close the window. In Checkout & Return, find " + r.getId() + " and click Check Out Selected.",
                r.getId() + " is checked out (the reservation survived maintenance).",
                () -> { click(window("Maintenance"), "Close"); click(window("Equipment Catalog"), "Checkout & Return…");
                    Window c = window("Checkout & Return"); type(c, 0, "jsmith"); click(c, "Find"); selectRow(c, r.getId());
                    click(c, "Check Out Selected"); },
                shows(r.getId() + " checked out at 2026-12-07 09:05."));
        writeCase();
        app.close();
    }

    private static void selectRowContaining(Window w, String text) throws Exception {
        on(() -> {
            for (JTable t : all(w, JTable.class)) {
                for (int r = 0; r < t.getRowCount(); r++) {
                    for (int c = 0; c < t.getColumnCount(); c++) {
                        if (String.valueOf(t.getValueAt(r, c)).contains(text)) {
                            t.setRowSelectionInterval(r, r);
                            return;
                        }
                    }
                }
            }
            throw new AssertionError("No row with " + text);
        });
    }

    static void at10() throws Exception {
        MovableClock clock = new MovableClock(T0);
        App app = begin("AT-10", "Persistence", "FR-35, FR-36, FR-37, NFR-01", clock);
        current.preconditions.add("Recovery after a forced shutdown and the absence of partial updates are also "
                + "proven by the JUnit tests DatabaseTransactionTest and CirculationServiceTest.");
        signIn("jsmith", "password1");
        Window cat = window("Equipment Catalog");
        step("Sign in as jsmith and reserve EQ-012 from 2026-12-08 10:00 to 12:00.", "The reservation is created.",
                () -> { selectRow(cat, "EQ-012"); click(cat, "Reserve Selected…"); Window f = window("Reserve");
                    type(f, 0, "2026-12-08 10:00"); type(f, 1, "2026-12-08 12:00"); click(f, "Confirm Reservation"); },
                shows("created: EQ-012"));
        step("Sign out, sign in as admin1, click Settings…, enter 45 and click OK.", "\"Pickup window saved.\" is shown.",
                () -> { click(cat, "Sign out"); signIn("admin1", "admin123"); click(window("Equipment Catalog"), "Settings…");
                    type(front(), 0, "45"); click(front(), "OK"); },
                shows("Pickup window saved."));
        step("Quit the application and start it again on the same database. Sign in as jsmith and open My Reservations.",
                "The EQ-012 reservation is still there, with pick-up by 10:45 (the saved 45-minute window).",
                () -> { app.close(); App again = new App(dbDir.resolve("AT-10.db"), clock); signIn("jsmith", "password1");
                    click(again.nav.getCurrent(), "My Reservations"); },
                shows("EQ-012", "2026-12-08 10:00", "2026-12-08 10:45", "Active"));
        step("Sign out, sign in as admin1 and click Settings….", "The saved value 45 is shown.",
                () -> { click(window("My Reservations"), "Sign out"); signIn("admin1", "admin123");
                    click(window("Equipment Catalog"), "Settings…"); },
                () -> {
                    List<JTextField> f = all(front(), JTextField.class);
                    String v = f.isEmpty() ? "(no field)" : f.get(0).getText();
                    return new Outcome("Settings shows " + v, "45".equals(v));
                });
        click(front(), "Cancel");
        writeCase();
        closeAll();
    }

    static void at11() throws Exception {
        MovableClock clock = new MovableClock(T0);
        App app = begin("AT-11", "Input handling and usability", "NFR-02, NFR-04, FR-14", clock);
        Window login = window("Sign In");
        step("Click Sign In with an empty username.", "\"Username is required.\" is shown; the application keeps running.",
                () -> click(login, "Sign In"), shows("Username is required."));
        signIn("jsmith", "password1");
        Window cat = window("Equipment Catalog");
        step("Sign in as jsmith, enter Start 2026-12-08 10:00 with End empty, and click Search.",
                "The error asks for both times and the End box is marked red.",
                () -> { type(cat, 1, "2026-12-08 10:00"); type(cat, 2, ""); click(cat, "Search"); },
                both(shows("Enter both a start and an end time"), fieldMarked("Equipment Catalog", 2, "End")));
        step("Enter Start \"tomorrow\" and End 2026-12-08 12:00, and click Search.",
                "The error explains the format and the Start box is marked red, keeping the typed text.",
                () -> { type(cat, 1, "tomorrow"); type(cat, 2, "2026-12-08 12:00"); click(cat, "Search"); },
                both(shows("is not a valid date and time"), fieldMarked("Equipment Catalog", 1, "Start")));
        step("Click Clear.", "Both boxes are empty and no longer marked.", () -> click(cat, "Clear"),
                () -> {
                    List<JTextField> f = new ArrayList<>(all(cat, JTextField.class));
                    boolean ok = f.get(1).getText().isEmpty() && f.get(2).getText().isEmpty() && !isRed(f.get(1))
                            && !isRed(f.get(2));
                    return new Outcome(ok ? "Start and End are empty and not marked" : "Boxes not cleared", ok);
                });
        click(cat, "Sign out");
        signIn("admin1", "admin123");
        step("Sign in as admin1, click Settings…, type \"abc\" and click OK.",
                "\"Enter a whole number of minutes.\" is shown; after closing it the settings box keeps \"abc\" for correction.",
                () -> { click(window("Equipment Catalog"), "Settings…"); type(front(), 0, "abc"); click(front(), "OK"); },
                shows("Enter a whole number of minutes."));
        step("Close the error.", "The settings box opens again with \"abc\" in it.", () -> click(front(), "OK"),
                () -> {
                    List<JTextField> f = all(front(), JTextField.class);
                    String v = f.isEmpty() ? "(no field)" : f.get(0).getText();
                    return new Outcome("Settings box shows \"" + v + "\"", "abc".equals(v));
                });
        step("Click Cancel.", "The catalog is still open; nothing was saved.", () -> click(front(), "Cancel"),
                windowShows("Equipment Catalog", "Signed in as admin1"));
        writeCase();
        app.close();
    }

    static void at12() throws Exception {
        current = new Case("AT-12", "Performance", "NFR-03");
        System.out.println("AT-12 Performance");
        current.preconditions.add("A new database with the demo data plus generated data: " + Performance.ITEMS
                + " items and " + Performance.RESERVATIONS + " reservations (five per item, never overlapping: three "
                + "active in the coming days and two finished in the past), held by " + (Performance.RESERVATIONS / 5)
                + " borrower accounts with at most 3 active reservations each.");
        current.preconditions.add("No windows are used; the test calls the same model operations the windows call, "
                + "and times each run with System.nanoTime.");
        current.preconditions.add("Computer: " + Performance.environment() + ".");
        Performance.Result r = Performance.run(dbDir.resolve("AT-12.db"));
        String[] row1 = {"1", "Create the data set in one transaction.",
            Performance.ITEMS + " items and " + Performance.RESERVATIONS + " reservations",
            r.items() + " items and " + r.reservations() + " reservations, created in " + Math.round(r.setupMillis()) + " ms",
            r.items() >= Performance.ITEMS && r.reservations() >= Performance.RESERVATIONS ? "PASS" : "FAIL", "—"};
        current.rows.add(row1);
        int n = 2;
        for (Performance.Timings t : new Performance.Timings[] {r.search(), r.reserve()}) {
            current.rows.add(new String[] {String.valueOf(n++), "Run \"" + t.name() + "\" " + Performance.RUNS
                    + " times in a row (details below).", "Each run finishes within 3 seconds.",
                String.format("min %.0f ms, average %.0f ms, max %.0f ms", t.min(), t.avg(), t.max()),
                t.passed() ? "PASS" : "FAIL", "—"});
        }
        current.passed = r.passed() && "PASS".equals(row1[4]);
        for (String[] row : current.rows) {
            System.out.printf("  AT-12 step %s: %s%n", row[0], "PASS".equals(row[4]) ? "PASS" : "FAIL  " + row[3]);
        }
        writeCase();
        StringBuilder md = new StringBuilder("\n## Timings");
        for (Performance.Timings t : new Performance.Timings[] {r.search(), r.reserve()}) {
            md.append("\n\n### ").append(t.name()).append("\n\n| Run | Time (ms) | What it did |\n|---|---|---|\n");
            for (int i = 0; i < t.millis().length; i++) {
                md.append(String.format("| %d | %.1f | %s |%n", i + 1, t.millis()[i], t.notes()[i].replace("|", "\\|")));
            }
        }
        Path report = outDir.resolve("AT-12-performance.md");
        Files.writeString(report, Files.readString(report) + md);
    }

    /** Closes every window. */
    static void closeAll() throws Exception {
        on(() -> {
            for (Window w : Window.getWindows()) {
                w.dispose();
            }
        });
    }

    // ---------------------------------------------------------------- main

    /**
     * Runs every acceptance test case and writes the reports.
     *
     * @param args optional: the output folder (default {@code docs/acceptance}), then the
     *             test cases to run, for example {@code AT-03,AT-04} (default all)
     * @throws Exception if the reports cannot be written
     */
    public static void main(String[] args) throws Exception {
        String os = System.getProperty("os.name").toLowerCase(Locale.ROOT);
        String platform = os.contains("win") ? "windows" : os.contains("mac") ? "macos" : "linux";
        Path root = Paths.get(args.length > 0 && !args[0].isBlank() ? args[0] : "docs/acceptance");
        outDir = root.resolve(platform);
        shotDir = outDir.resolve("screenshots");
        dbDir = Files.createTempDirectory("acceptance-db");
        Files.createDirectories(shotDir);
        System.out.println("Acceptance tests on " + platform + " → " + outDir.toAbsolutePath());

        Act[] cases = {AcceptanceRun::at01, AcceptanceRun::at02, AcceptanceRun::at03, AcceptanceRun::at04,
            AcceptanceRun::at05, AcceptanceRun::at06, AcceptanceRun::at07, AcceptanceRun::at08, AcceptanceRun::at09,
            AcceptanceRun::at10, AcceptanceRun::at11, AcceptanceRun::at12};
        String only = args.length > 1 ? args[1] : "";
        for (int i = 0; i < cases.length; i++) {
            Act c = cases[i];
            if (!only.isEmpty() && !only.contains(String.format("AT-%02d", i + 1))) {
                continue;
            }
            try {
                c.run();
            } catch (Exception | AssertionError e) {
                System.out.println("  stopped: " + e);
                if (current != null) {
                    current.passed = false;
                    current.rows.add(new String[] {"—", "Test stopped", "—", "Error: " + e, "FAIL", "—"});
                    writeCase();
                }
                closeAll();
            }
        }

        StringBuilder md = new StringBuilder("# Acceptance test results (" + platform + ")\n\n");
        md.append(environment()).append("  \n**Pickup window:** 30 minutes, except AT-05 (1 minute) and AT-10 (45 minutes)."
                + "  \n**Clock:** set by the test program to ").append(fmt(T0))
                .append(" at the start of each test case.\n\n| Test | Title | Requirements | Result | Report |\n|---|---|---|---|---|\n");
        int failed = 0;
        for (String[] s : SUMMARY) {
            md.append("| ").append(String.join(" | ", s)).append(" |\n");
            failed += "FAIL".equals(s[3]) ? 1 : 0;
        }
        md.append("\n**").append(SUMMARY.size() - failed).append(" of ").append(SUMMARY.size()).append(" passed.**\n");
        Files.writeString(outDir.resolve("SUMMARY.md"), md.toString());
        System.out.println((SUMMARY.size() - failed) + " of " + SUMMARY.size() + " acceptance tests passed. See "
                + outDir.resolve("SUMMARY.md").toAbsolutePath());
        System.exit(0);
    }
}
