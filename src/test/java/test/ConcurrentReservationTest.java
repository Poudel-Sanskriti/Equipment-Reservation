package test;

import static org.junit.jupiter.api.Assertions.assertEquals;

import equipmentReservation.model.ReservationConflictException;
import equipmentReservation.model.ReservationSystem;
import equipmentReservation.model.Role;
import equipmentReservation.model.Session;
import equipmentReservation.model.User;
import equipmentReservation.model.persistence.Database;
import equipmentReservation.model.persistence.ReservationRepository;
import equipmentReservation.model.persistence.SampleDataSeeder;
import equipmentReservation.model.persistence.UserRepository;
import equipmentReservation.util.PasswordHasher;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Proves that simultaneous reservations for the same slot never double-book
 * (FR-12, NFR-07). All threads wait at a start gate and call reserve at the
 * same moment.
 */
class ConcurrentReservationTest {

    private static final ZoneId ZONE = ZoneId.systemDefault();
    private static final Clock CLOCK = Clock.fixed(LocalDateTime.of(2026, 11, 30, 9, 0).atZone(ZONE).toInstant(), ZONE);
    private static final LocalDateTime START = LocalDateTime.of(2026, 12, 1, 10, 0);
    private static final int THREADS = 10;
    private static final String ITEM = "EQ-004";

    @TempDir
    Path dir;

    private Path file;
    private Database db;

    @BeforeEach
    void setUp() throws Exception {
        file = dir.resolve("concurrent.db");
        db = new Database(file.toString());
        db.createSchema();
        new SampleDataSeeder(db).seedIfEmpty();
        UserRepository users = new UserRepository(db);
        for (int i = 0; i < THREADS; i++) {
            String salt = PasswordHasher.newSalt();
            users.save(new User("borrower" + i, PasswordHasher.hash("pw" + i, salt), salt, Role.BORROWER));
        }
    }

    /** What happened in each thread. */
    private record Outcome(int successes, int conflicts, List<Throwable> other) {}

    private ReservationSystem borrower(Database database, int i) throws Exception {
        Session session = new Session(new UserRepository(database));
        session.signIn("borrower" + i, "pw" + i);
        return new ReservationSystem(database, session, CLOCK);
    }

    /** Runs one reserve call per system, all released by the same start gate. */
    private Outcome race(List<ReservationSystem> systems, List<LocalDateTime[]> periods) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(systems.size());
        CountDownLatch ready = new CountDownLatch(systems.size());
        CountDownLatch startGate = new CountDownLatch(1);
        List<Future<?>> futures = new ArrayList<>();
        for (int i = 0; i < systems.size(); i++) {
            ReservationSystem system = systems.get(i);
            LocalDateTime[] period = periods.get(i);
            Callable<Object> task = () -> {
                ready.countDown();
                startGate.await();
                return system.reserve(ITEM, period[0], period[1]);
            };
            futures.add(pool.submit(task));
        }
        ready.await();
        startGate.countDown();
        int successes = 0;
        int conflicts = 0;
        List<Throwable> other = new ArrayList<>();
        for (Future<?> f : futures) {
            try {
                f.get(30, TimeUnit.SECONDS);
                successes++;
            } catch (ExecutionException e) {
                if (e.getCause() instanceof ReservationConflictException) {
                    conflicts++;
                } else {
                    other.add(e.getCause());
                }
            }
        }
        pool.shutdownNow();
        return new Outcome(successes, conflicts, other);
    }

    private int activeRows() throws Exception {
        return new ReservationRepository(db).findActiveByEquipment(ITEM).size();
    }

    @RepeatedTest(50)
    void exactlyOneOfTenSimultaneousRequestsWins() throws Exception {
        List<ReservationSystem> systems = new ArrayList<>();
        List<LocalDateTime[]> periods = new ArrayList<>();
        for (int i = 0; i < THREADS; i++) {
            systems.add(borrower(db, i));
            periods.add(new LocalDateTime[] {START, START.plusHours(2)});
        }
        Outcome o = race(systems, periods);
        assertEquals(List.of(), o.other(), "no thread may fail for another reason (e.g. database locked)");
        assertEquals(1, o.successes());
        assertEquals(THREADS - 1, o.conflicts());
        assertEquals(1, activeRows());
    }

    @Test
    void nonOverlappingSimultaneousRequestsAllSucceed() throws Exception {
        List<ReservationSystem> systems = new ArrayList<>();
        List<LocalDateTime[]> periods = new ArrayList<>();
        for (int i = 0; i < THREADS; i++) {
            systems.add(borrower(db, i));
            periods.add(new LocalDateTime[] {START.plusHours(i), START.plusHours(i + 1)});
        }
        Outcome o = race(systems, periods);
        assertEquals(List.of(), o.other());
        assertEquals(THREADS, o.successes());
        assertEquals(THREADS, activeRows());
    }

    @Test
    void twoDatabaseInstancesOnTheSameFileStillHaveOneWinner() throws Exception {
        Database second = new Database(file.toString());
        List<ReservationSystem> systems = List.of(borrower(db, 0), borrower(second, 1));
        List<LocalDateTime[]> periods = List.of(
                new LocalDateTime[] {START, START.plusHours(2)},
                new LocalDateTime[] {START.plusHours(1), START.plusHours(3)});
        Outcome o = race(systems, periods);
        assertEquals(List.of(), o.other());
        assertEquals(1, o.successes());
        assertEquals(1, o.conflicts());
        assertEquals(1, activeRows());
    }
}
