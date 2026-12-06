# Acceptance tests

The acceptance tests (SRS section 7) run through the real application windows. A test program
(`src/test/java/acceptance/AcceptanceRun.java`) starts the application on a fresh demo database for each
test case, clicks buttons and types into fields like a user, and after every step saves a screenshot of all
open windows and pop-ups and records the text the screen actually shows. A step passes when that text contains
the expected result from the SRS. The SRS requires the tests on both macOS and Windows (NFR-09), so the same
program is run on each.

## Running

| Platform | Command (from the project folder) | Output |
|---|---|---|
| macOS | `./gradlew acceptance` | `docs/acceptance/macos/` |
| Windows | `gradlew.bat acceptance` | `docs/acceptance/windows/` |

It takes about 5 minutes and opens and closes windows by itself; don't click or type while it runs.
AT-05 waits up to a minute on purpose, to show the once-a-minute expiration check working.
To run some cases only: `./gradlew acceptance -Ponly=AT-03,AT-04`.

Each platform folder holds `SUMMARY.md` (results, computer, Java version, date), one report per test case,
and `screenshots/`. Each report lists the requirements, preconditions, pickup window, and for every step the
action, expected result, actual result, PASS/FAIL and its screenshot.

**Clock.** The test program sets the application's clock to 2026-12-07 08:30 at the start of each test case
and moves it forward only where a step says so (for example "the clock moves to 09:05"), so the dates and
results are the same on every computer and no step has to wait for real time to pass.

**Pickup window.** 30 minutes, except AT-05 (set to 1 minute in the test) and AT-10 (set to 45 to show it is saved).

## Test cases

| Test | Title | Requirements |
|---|---|---|
| AT-01 | Sign-in and roles | FR-01, FR-02, NFR-08 |
| AT-02 | Catalog search and availability | FR-03 to FR-07, FR-16 |
| AT-03 | Reservation rules and conflicts | FR-08 to FR-11, FR-13, FR-14, NFR-04 |
| AT-04 | Concurrent requests | FR-12, NFR-07 |
| AT-05 | Expiration | FR-15 to FR-17, FR-38 |
| AT-06 | Cancellation and history | FR-18, FR-19 |
| AT-07 | Equipment administration | FR-20 to FR-23 |
| AT-08 | Checkout and return | FR-24 to FR-30 |
| AT-09 | Maintenance | FR-31 to FR-34 |
| AT-10 | Persistence | FR-35 to FR-37, NFR-01 |
| AT-11 | Input handling and usability | NFR-02, NFR-04, FR-14 |
| AT-12 | Performance (1,000 items, 5,000 reservations, 20 timed runs each) | NFR-03 |

AT-12 does not use the windows: it builds the NFR-03 data set and times the same model operations the
catalog and the reservation form call, and its report lists every run's time and the computer and Java version.
The same check runs as a JUnit test with `./gradlew performanceTest` (skipped by the normal `test` task).

Requirement-by-requirement
coverage by JUnit tests and acceptance tests is in [traceability.md](traceability.md).

`track-b.md` is the earlier manual checklist for the administrator screens, kept for reference.
