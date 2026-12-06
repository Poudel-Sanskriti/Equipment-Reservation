# Equipment Reservation and Checkout System

CS 4398 · Fall 2026 · Group 9: Sanskriti Poudel, Thomas Platt, Theo Kliewer

## The problem

University departments and libraries share equipment such as laptops, cameras, projectors and calculators. When reservations, checkouts, returns and maintenance are tracked in separate or informal records, nobody has one reliable view of what is available, who has it, and what condition it is in, and the same item can end up promised to two people.

This project is a Java desktop application for one organization that keeps all of that in one place and enforces the rules:

- **Borrowers** search the catalog, check whether an item is free for a period, reserve it, cancel, and see their history.
- **Administrators** manage equipment, check items out and back in, and put items under maintenance.
- An item can never be double-booked, even when two requests arrive at the same time.
- Reservations that are not picked up within the pickup window expire automatically.
- Items under maintenance cannot be reserved or checked out.

Built with Java 17, Swing, the MVC pattern, a local SQLite database, and JUnit 5 tests. The requirements are in the SRS, [`ctxt/SRS_Group9.pdf`](ctxt/SRS_Group9.pdf).

## Running the application

Requires **Java 17 or newer**; nothing else needs to be installed (the Gradle wrapper downloads Gradle and the libraries). On Windows, use `gradlew.bat` instead of `./gradlew`.

```bash
./gradlew run
```

The data is kept in `equipment-reservation.db` in the project folder. The first run creates it with demo data: 24 items in 6 categories (two of them non-operational) and the accounts below. To use another database file: `./gradlew run --args="other.db"`.

To build one runnable file and start it without Gradle:

```bash
./gradlew fatJar
java -jar build/libs/equipment-reservation-1.0-SNAPSHOT-all.jar
```

### Demo accounts

| Username | Password | Role |
|---|---|---|
| `admin1` | `admin123` | Administrator |
| `jsmith` | `password1` | Borrower |
| `mlee` | `password2` | Borrower |

## Using the application

**Borrower**

- **Catalog:** search by name (any part, any case) and category. Enter a Start and End (`YYYY-MM-DD HH:mm`) and click Search to see, for that period, whether each item is *Available* or *Unavailable* and why. Select an item to see its details.
- **Reserve:** select an item and click *Reserve Selected…* (or double-click it), enter the period and confirm. A rejected request says why; when a time is wrong, its field is marked in red.
- **My Reservations:** the *Active* tab shows active and checked-out reservations with their pick-up deadline; select one and cancel it. The *History* tab shows every reservation with its status and its checkout and return times.

**Administrator**

- **Equipment…:** add and edit items, and *Return to Service* a non-operational item (condition Good or Fair).
- **Checkout & Return…:** find reservations by borrower, item or status; check out an active reservation; record a return with its condition (*Damaged* makes the item non-operational); see overdue checkouts.
- **Maintenance…:** open maintenance for an item after reviewing its active reservations, and close it when the item is fixed.
- **Settings…:** change the pickup window (1 to 1440 minutes).

### Main rules

| Rule | Requirement |
|---|---|
| A reservation needs a start and an end; the start can't be in the past and the end must be after the start | FR-08 |
| At most 7 days long; at most 3 active reservations per borrower | FR-10 |
| No overlapping reservations for an item; one ending when another starts is allowed | FR-11 |
| Two requests for the same item at the same moment: at most one succeeds | FR-12 |
| Pick up by the earlier of the end and start + pickup window (default 30 minutes), or the reservation expires | FR-15 to FR-17 |
| Non-operational, checked-out and under-maintenance items can't be reserved or checked out | FR-09, FR-26, FR-32 |
| Records are never deleted; a failed operation leaves no partial change | FR-22, FR-37 |

## Building and testing

| Command | What it does |
|---|---|
| `./gradlew build` | Compile and run the JUnit tests |
| `./gradlew test` | Run the JUnit tests |
| `./gradlew performanceTest` | Run the NFR-03 performance test (1,000 items, 5,000 reservations) |
| `./gradlew acceptance` | Run the acceptance tests through the real windows; reports and screenshots go to `docs/acceptance/<platform>/` |
| `./gradlew javadoc` | Generate the API documentation, for every visibility level, into `build/docs/javadoc` |

## Project structure

```
src/main/java/equipmentReservation/
    Main.java                 starts the application
    model/                    domain classes, rules and services; no dependency on the view
        admin/                administrator services: equipment, settings, checkout/return, maintenance
        persistence/          SQLite database, transactions and repositories
    view/                     Swing windows and dialogs
    controller/               one controller per window, plus AppNavigator, which switches windows
    util/                     date-time format and password hashing
src/test/java/
    test/                     JUnit tests
    acceptance/               acceptance and performance test program
docs/                         design write-up, UML diagrams, acceptance tests, progress tracking
prompts/                      the prompts used to build each increment
ctxt/                         the SRS
```

The MVC classes follow John Hunt's pattern: models extend `AbstractModel` and notify `ModelListener`s with `ModelEvent`s; views extend `JFrameView`; controllers extend `AbstractController`.

## Documentation

| Document | Where |
|---|---|
| Requirements (SRS) | [`ctxt/SRS_Group9.pdf`](ctxt/SRS_Group9.pdf) |
| System structure and critical algorithms | [`docs/architecture.md`](docs/architecture.md) |
| Final class diagrams and statecharts (PlantUML, reverse-engineered from the code) | [`docs/uml/final/`](docs/uml/final/) |
| Acceptance tests, results on macOS and Windows, requirement traceability | [`docs/acceptance/`](docs/acceptance/) |
| Progress tracking | [`docs/tracking.md`](docs/tracking.md) |
| Prompts for each increment | [`prompts/`](prompts/) |
| API documentation (Javadoc) | `./gradlew javadoc`, then open `build/docs/javadoc/index.html` |
