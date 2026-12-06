package acceptance;

import equipmentReservation.model.Equipment;
import equipmentReservation.model.ReservationConflictException;
import equipmentReservation.model.ReservationSystem;
import equipmentReservation.model.Session;
import equipmentReservation.model.persistence.Database;
import equipmentReservation.model.persistence.SampleDataSeeder;
import equipmentReservation.model.persistence.UserRepository;
import equipmentReservation.util.DateTimes;
import equipmentReservation.util.PasswordHasher;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The NFR-03 performance test: with 1,000 items and 5,000 reservations, 20
 * consecutive catalog searches and 20 consecutive reservation checks must each
 * finish within 3 seconds. Used by acceptance test AT-12 and by the JUnit test
 * {@code test.PerformanceTest}.
 */
public final class Performance {

    /** Items in the data set (NFR-03). */
    public static final int ITEMS = 1000;

    /** Reservations in the data set (NFR-03). */
    public static final int RESERVATIONS = 5000;

    /** Consecutive timed runs of each operation (NFR-03). */
    public static final int RUNS = 20;

    /** The limit for each run, in milliseconds (NFR-03). */
    public static final long LIMIT_MS = 3000;

    /** Clock time of the test: the same as the acceptance tests. */
    static final LocalDateTime NOW = AcceptanceRun.T0;

    /** Borrower accounts holding the data set's reservations; 5 each, at most 3 active (FR-10). */
    private static final int BORROWERS = RESERVATIONS / 5;

    private Performance() {
    }

    /**
     * The times of one operation's runs.
     *
     * @param name   what was timed
     * @param millis each run's time in milliseconds, in order
     * @param notes  what each run did
     */
    public record Timings(String name, double[] millis, String[] notes) {
        /** @return the slowest run in milliseconds */
        public double max() {
            double m = 0;
            for (double v : millis) {
                m = Math.max(m, v);
            }
            return m;
        }

        /** @return the fastest run in milliseconds */
        public double min() {
            double m = Double.MAX_VALUE;
            for (double v : millis) {
                m = Math.min(m, v);
            }
            return m;
        }

        /** @return the average in milliseconds */
        public double avg() {
            double s = 0;
            for (double v : millis) {
                s += v;
            }
            return s / millis.length;
        }

        /** @return true if every run finished within the limit */
        public boolean passed() {
            return max() <= LIMIT_MS;
        }
    }

    /**
     * The result of a performance run.
     *
     * @param items        items in the database
     * @param reservations reservations in the database before the timed runs
     * @param setupMillis  time to create the data set
     * @param search       the catalog search timings
     * @param reserve      the reservation check timings
     */
    public record Result(int items, int reservations, double setupMillis, Timings search, Timings reserve) {
        /** @return true if both operations met the limit on every run */
        public boolean passed() {
            return search.passed() && reserve.passed() && items >= ITEMS && reservations >= RESERVATIONS;
        }
    }

    /**
     * Describes the computer and Java version, as NFR-03 requires.
     *
     * @return the environment, one line
     */
    public static String environment() {
        Runtime rt = Runtime.getRuntime();
        return System.getProperty("os.name") + " " + System.getProperty("os.version") + " ("
                + System.getProperty("os.arch") + "), " + rt.availableProcessors() + " CPU cores, "
                + (rt.maxMemory() / (1024 * 1024)) + " MB max heap, Java " + System.getProperty("java.version")
                + " (" + System.getProperty("java.vendor") + ")";
    }

    /**
     * Builds the data set in a new database file and times the operations.
     *
     * @param file the database file to create (deleted first if it exists)
     * @return the timings
     * @throws Exception if the database cannot be built or an operation fails unexpectedly
     */
    public static Result run(Path file) throws Exception {
        java.nio.file.Files.deleteIfExists(file);
        Database db = new Database(file.toString());
        db.createSchema();
        new SampleDataSeeder(db).seedIfEmpty();
        long t = System.nanoTime();
        build(db);
        double setup = (System.nanoTime() - t) / 1e6;
        Clock clock = Clock.fixed(NOW.atZone(ZoneId.systemDefault()).toInstant(), ZoneId.systemDefault());
        int items;
        int reservations;
        try (Connection conn = db.getConnection(); var st = conn.createStatement()) {
            var rs = st.executeQuery("SELECT (SELECT COUNT(*) FROM equipment), (SELECT COUNT(*) FROM reservations)");
            rs.next();
            items = rs.getInt(1);
            reservations = rs.getInt(2);
        }
        return new Result(items, reservations, setup, timeSearches(db, clock), timeReservations(db, clock));
    }

    /** Adds borrowers, items and reservations in one transaction, so the setup is quick. */
    private static void build(Database db) throws Exception {
        String salt = PasswordHasher.newSalt();
        String hash = PasswordHasher.hash("password1", salt);
        String[] categories = {"Laptop", "Camera", "Projector", "Calculator", "Tablet", "Audio"};
        db.<Exception>inTransaction(conn -> {
            try (PreparedStatement u = conn.prepareStatement(
                    "INSERT INTO users (username, password_hash, salt, role) VALUES (?, ?, ?, 'BORROWER')")) {
                for (int b = 1; b <= BORROWERS + RUNS; b++) {
                    u.setString(1, b <= BORROWERS ? String.format("perf%04d", b) : String.format("timing%02d", b - BORROWERS));
                    u.setString(2, hash);
                    u.setString(3, salt);
                    u.addBatch();
                }
                u.executeBatch();
            }
            int existing;
            try (var st = conn.createStatement(); var rs = st.executeQuery("SELECT COUNT(*) FROM equipment")) {
                rs.next();
                existing = rs.getInt(1);
            }
            List<String> ids = new ArrayList<>();
            try (var st = conn.createStatement(); var rs = st.executeQuery("SELECT id FROM equipment ORDER BY id")) {
                while (rs.next()) {
                    ids.add(rs.getString(1));
                }
            }
            try (PreparedStatement e = conn.prepareStatement("INSERT INTO equipment (id, name, category, description, "
                    + "condition, operational_status) VALUES (?, ?, ?, ?, ?, ?)")) {
                for (int i = existing + 1; i <= ITEMS; i++) {
                    String id = String.format("PERF-%04d", i);
                    ids.add(id);
                    e.setString(1, id);
                    e.setString(2, categories[i % categories.length] + " unit " + i);
                    e.setString(3, categories[i % categories.length]);
                    e.setString(4, "Performance test item");
                    e.setString(5, i % 10 == 0 ? "FAIR" : "GOOD");
                    e.setString(6, i % 20 == 0 ? "NON_OPERATIONAL" : "OPERATIONAL");
                    e.addBatch();
                }
                e.executeBatch();
            }
            // Five reservations per item that never overlap: three active ones in the next days
            // and two finished ones in the past, spread over the borrowers (at most 3 active each).
            int[] days = {1, 3, 5, -2, -4};
            String[] statuses = {"ACTIVE", "ACTIVE", "ACTIVE", "COMPLETED", "EXPIRED"};
            try (PreparedStatement r = conn.prepareStatement("INSERT INTO reservations (id, borrower, equipment_id, "
                    + "start_time, end_time, created_at, status) VALUES (?, ?, ?, ?, ?, ?, ?)")) {
                int n = 0;
                for (int k = 0; k < 5; k++) {
                    for (int i = 0; i < ITEMS && n < RESERVATIONS; i++) {
                        LocalDateTime start = NOW.toLocalDate().plusDays(days[k]).atTime(10, 0);
                        r.setString(1, "R-" + (1001 + n));
                        r.setString(2, String.format("perf%04d", (k < 3 ? i : i + k) % BORROWERS + 1));
                        r.setString(3, ids.get(i));
                        r.setString(4, DateTimes.format(start));
                        r.setString(5, DateTimes.format(start.plusHours(2)));
                        r.setString(6, DateTimes.format(start.minusDays(7)));
                        r.setString(7, statuses[k]);
                        r.addBatch();
                        n++;
                    }
                }
                r.executeBatch();
            }
        });
    }

    /**
     * Times what the catalog does for a search with a period: list the matches, read the
     * current restrictions, and check availability for the period (FR-04 to FR-07, FR-16).
     */
    private static Timings timeSearches(Database db, Clock clock) throws Exception {
        Session s = new Session(new UserRepository(db));
        s.signIn("perf0001", "password1");
        ReservationSystem system = new ReservationSystem(db, s, clock);
        double[] ms = new double[RUNS];
        String[] notes = new String[RUNS];
        String[] names = {"", "laptop", "unit 1", "camera", ""};
        for (int i = 0; i < RUNS; i++) {
            String name = names[i % names.length];
            String category = i % 4 == 3 ? "Projector" : null;
            LocalDateTime from = NOW.toLocalDate().plusDays(1 + i % 5).atTime(9 + i % 4, 0);
            long t = System.nanoTime();
            int total = system.searchCatalog("", null).size();
            List<Equipment> items = system.searchCatalog(name, category);
            system.getEquipmentRestrictions(items);
            Map<String, String> unavailable = system.checkAvailability(items, from, from.plusHours(2));
            ms[i] = (System.nanoTime() - t) / 1e6;
            notes[i] = "name \"" + name + "\"" + (category == null ? "" : ", category " + category) + ", period "
                    + DateTimes.format(from) + " +2 h: " + items.size() + " of " + total + " items listed, "
                    + unavailable.size() + " unavailable";
        }
        return new Timings("Catalog search with availability", ms, notes);
    }

    /**
     * Times reservation requests, alternating ones that overlap an existing reservation
     * (rejected) with ones for a free period (created) (FR-08 to FR-13).
     */
    private static Timings timeReservations(Database db, Clock clock) throws Exception {
        double[] ms = new double[RUNS];
        String[] notes = new String[RUNS];
        for (int i = 0; i < RUNS; i++) {
            Session s = new Session(new UserRepository(db));
            s.signIn(String.format("timing%02d", i + 1), "password1");
            ReservationSystem system = new ReservationSystem(db, s, clock);
            boolean conflict = i % 2 == 0;
            int n = 101 + i * 37;
            String item = String.format("PERF-%04d", n % 20 == 0 ? n + 1 : n); // skip non-operational items
            LocalDateTime from = NOW.toLocalDate().plusDays(conflict ? 1 : 2).atTime(conflict ? 11 : 10, 0);
            String outcome;
            long t = System.nanoTime();
            try {
                outcome = "created " + system.reserve(item, from, from.plusHours(2)).getId();
            } catch (ReservationConflictException e) {
                outcome = "rejected: overlaps an existing reservation";
            }
            ms[i] = (System.nanoTime() - t) / 1e6;
            boolean expected = conflict == outcome.startsWith("rejected");
            notes[i] = item + " " + DateTimes.format(from) + " +2 h: " + outcome + (expected ? "" : " (UNEXPECTED)");
            if (!expected) {
                throw new IllegalStateException("Reservation check gave the wrong answer: " + notes[i]);
            }
        }
        return new Timings("Reservation check", ms, notes);
    }
}
