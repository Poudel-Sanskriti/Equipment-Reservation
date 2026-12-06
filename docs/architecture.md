# System structure and critical algorithms

This document describes how the Equipment Reservation and Checkout System is built and explains its two
critical algorithms: preventing double booking when requests arrive at the same time, and expiring
reservations that are not picked up. Requirement numbers refer to the SRS ([`ctxt/SRS_Group9.pdf`](../ctxt/SRS_Group9.pdf)).
The class diagrams and statecharts are in [`docs/uml/final/`](uml/final/).

## 1. Structure

The application is a single Java 17 desktop program with a Swing interface and a local SQLite database.
The code is split into the course's MVC packages (NFR-05):

| Package | Contents |
|---|---|
| `equipmentReservation` | `Main`: opens the database, creates it with demo data on first run, expires overdue reservations, starts the expiration timer and shows the Sign In window. |
| `model` | Domain classes (`User`, `Equipment`, `Reservation`), enumerations, exceptions, the MVC base types (`Model`, `AbstractModel`, `ModelListener`, `ModelEvent`), `Session` (who is signed in), `ReservationSystem` (catalog, availability, reservations, cancellation, history) and `ExpirationService`. |
| `model.admin` | Administrator services: `EquipmentService`, `SettingsService`, and `CirculationService` (checkout, return, overdue list, maintenance). |
| `model.persistence` | `Database` (connections and transactions), the repositories for users, equipment and reservations, `SqliteAdminStore`, and `SampleDataSeeder`. |
| `view` | Swing windows: `LoginView`, `CatalogView`, `ReserveDialog`, `MyReservationsView`, `EquipmentManagementDialog`, `CirculationDialog`, plus `JFrameView`, `Theme` and `Ui`. |
| `controller` | One controller per window (`LoginController`, `CatalogController`, `ReserveController`, `MyReservationsController`), the base class `AbstractController`, and `AppNavigator`, which opens and switches windows. |
| `util` | `DateTimes` (the `YYYY-MM-DD HH:mm` format, FR-39) and `PasswordHasher`. |

The model never imports the view or the controller, so every rule can be tested without a window; the JUnit
tests do exactly that.

### MVC flow

The MVC classes follow John Hunt's pattern. A view turns a user gesture into a named operation and sends it to
its controller; the controller calls the model; the model changes state and notifies its listeners; the views
that listen refresh themselves.

```mermaid
sequenceDiagram
    actor User
    participant V as ReserveDialog (view)
    participant C as ReserveController
    participant M as ReservationSystem (model)
    participant DB as SQLite
    participant L as CatalogView / MyReservationsView
    User->>V: click Confirm Reservation
    V->>C: send("confirm") → operation("confirm")
    C->>C: parse Start and End (DateTimes)
    C->>M: reserve(item, start, end)
    M->>DB: one IMMEDIATE transaction: expire, check, save
    M-->>L: notifyChanged(RESERVATION_ADDED)
    L->>L: refresh the table
    C-->>V: close the form; the catalog shows the confirmation
```

Errors travel the other way: the model throws a checked exception (`ValidationException`,
`ReservationConflictException`, `AuthorizationException`, `NotFoundException`, `InvalidOperationException`),
and the controller shows its message in the window. When a typed time can't be read, or the end is not after
the start, it also marks that Start or End field in red (FR-14, NFR-04).

### Roles and security

`Session` signs a user in by checking the password against a salted PBKDF2-HMAC-SHA256 hash (65,536
iterations, 16-byte random salt per user); passwords are never stored (NFR-08). The role comes from the
account, not from the screen (FR-01). Every model operation checks the sign-in or the role itself
(`session.requireSignedIn()`, `session.requireRole(...)`), so the rules hold even when the model is called
without the interface (NFR-08).

### Database

The database has seven tables: `users`, `equipment`, `reservations`, `checkouts`, `maintenance_records`,
`settings` and `equipment_service_history` (FR-35). Three safeguards apply to every table:

- **Foreign keys** are switched on, so every reservation, checkout and maintenance record refers to an existing user or item.
- **Nothing is ever deleted**: a trigger on every table rejects `DELETE`. Status changes keep the full history (FR-22).
- **All or nothing**: every change runs through `Database.inTransaction`, which commits only if the whole operation succeeds and rolls back on any exception (FR-37, NFR-01).

An index on `reservations (equipment_id, status)` speeds up the overlap and availability checks.

### Threads

The interface runs on the Swing event thread. One more thread, a daemon called `expiration`, runs the expiration
check every 60 seconds (section 3). When it expires a reservation, the model notifies the views from that thread,
so the views refresh with `SwingUtilities.invokeLater`. Each operation opens its own database connection;
connections are never shared between threads.

## 2. Algorithm: no double booking, even at the same moment (FR-11, FR-12)

### The overlap rule

Two periods overlap when each one starts before the other ends:

```
a.start < b.end  &&  b.start < a.end
```

Periods are half-open: a reservation that ends at 12:00 and one that starts at 12:00 do not overlap (FR-11).
The same rule decides both whether a new reservation is accepted (`ReservationSystem.reserve`) and whether an
item is shown as available for a period (`ReservationSystem.checkAvailability`), so the catalog and the
reservation form always agree. Only `ACTIVE` reservations block a new one; cancelled, expired and completed ones
never do (FR-17, FR-18). A checked-out item is blocked by its open checkout.

### The checks, in order

`reserve` runs these checks and the save inside **one** transaction:

1. Expire overdue reservations first, so an expired reservation can't block the period (FR-16).
2. The item exists and is operational (FR-09).
3. The item is not under maintenance and not checked out (FR-09, FR-32).
4. The borrower has fewer than 3 active reservations (FR-10).
5. No active reservation for the item overlaps the period (FR-11).
6. Save the reservation with the next ID and the status `ACTIVE` (FR-13).

The start, end, 7-day and no-past-start rules (FR-08, FR-10) are checked before the transaction starts, since they
don't depend on stored data.

### Why only one request can win (FR-12)

Checking and then saving is a classic race: two requests could both check, both find the period free, and both
save. The system prevents this with SQLite's locking, which works the same whether the two requests come from two
threads or from two copies of the program using the same database file:

- Every connection opens its transactions in **IMMEDIATE** mode. An IMMEDIATE transaction takes the database's
  write lock when it **begins**, before it reads anything. Only one connection can hold that lock.
- The second request therefore waits at the start of its transaction (up to a 5-second busy timeout) until the first
  has committed. When it continues, it reads the database **after** the first reservation was saved, finds the
  overlap at step 5, and is rejected with `ReservationConflictException`.

```mermaid
sequenceDiagram
    participant A as Request A (jsmith)
    participant DB as SQLite
    participant B as Request B (mlee)
    A->>DB: BEGIN IMMEDIATE (gets the write lock)
    B->>DB: BEGIN IMMEDIATE (waits for the lock)
    A->>DB: check: no overlap → save R-1001
    A->>DB: COMMIT (releases the lock)
    DB-->>B: lock granted
    B->>DB: check: overlaps R-1001 → reject
    B->>DB: ROLLBACK
```

**Evidence.** `ConcurrentReservationTest` starts 10 threads at the same instant with a `CountDownLatch`, all
requesting the same item and period, and repeats this 50 times: every time exactly one succeeds and nine are
rejected. It also checks that 10 non-overlapping requests all succeed, and that two separate `Database` objects on
the same file still give exactly one winner. Acceptance test AT-04 shows the same through two running copies of
the application.

## 3. Algorithm: expiring uncollected reservations (FR-15 to FR-17, FR-38)

### The pickup deadline

A reservation must be picked up by its **pickup deadline**, the earlier of its end and its start plus the pickup
window (FR-15):

```
deadline = min(end, start + pickupWindow)
```

The pickup window is a setting: 30 minutes by default, 1 to 1440 minutes, changed only by an administrator. An
`ACTIVE` reservation expires when the current time, to the minute, is at or after its deadline (FR-15).
`ExpirationService.pickupDeadline` is the only place the formula is written, and the My Reservations "Pick up
by" column, the checkout rule and the expiration all use it.

### When it runs

`ExpirationService.expireOverdue` marks every overdue `ACTIVE` reservation as `EXPIRED`. It runs:

- **at startup**, in `Main`, so reservations that expired while the program was closed are updated (FR-38);
- **every 60 seconds** while the program is open, on the `expiration` thread (FR-16);
- **before** each availability search and My Reservations refresh, and at the start of each reservation and
  cancellation, inside that operation's own transaction (FR-16);
- **at checkout**: if the selected reservation has passed its deadline, it is marked expired and the checkout is
  refused (FR-17, FR-25).

### Why expiring, cancelling and checking out can't collide

Expiring and cancelling are guarded updates that only change a reservation that is still active:

```sql
UPDATE reservations SET status = 'EXPIRED'   WHERE id = ? AND status = 'ACTIVE'
UPDATE reservations SET status = 'CANCELLED' WHERE id = ? AND status = 'ACTIVE'
```

Checkout re-reads the reservation, refuses it unless it is still active and before its deadline, and only then
records the checkout, all inside its own IMMEDIATE transaction. Because these transactions run one at a time,
a reservation can end up in exactly one of the states: if the expiration check gets
there first, the cancellation or checkout sees it is no longer active and is refused; if the checkout gets there
first, the expiration check skips it. An expired reservation never blocks availability and can never be checked
out (FR-17).

**Evidence.** `ExpirationTest` moves a test clock and checks that a reservation expires exactly at the end of the
pickup window, that a short reservation expires at its end, that a longer window moves the deadline, that a
checked-out reservation never expires, that an expired period can be reserved again, that the startup sweep
works after reopening the database, and that the views are notified only when something expired. Acceptance test AT-05 shows it in
the running application: with a 1-minute window, the reservation leaves the Active tab by itself within a minute,
and a reservation that expired while the program was closed is shown as Expired after a restart.

## 4. Testing

| Kind | What | How to run |
|---|---|---|
| Unit and integration | JUnit tests for every rule, the concurrency, expiration, persistence and controllers | `./gradlew test` |
| Performance (NFR-03) | 1,000 items, 5,000 reservations; 20 searches and 20 reservation checks, each within 3 seconds | `./gradlew performanceTest` |
| Acceptance (SRS section 7) | AT-01 to AT-12 through the real windows, with a screenshot of every step, on macOS and Windows | `./gradlew acceptance` |

The acceptance reports and the requirement-to-test table are in [`docs/acceptance/`](acceptance/).
