# AT-10 Persistence

**Requirements:** FR-35, FR-36, FR-37, NFR-01  
**Result:** PASS  
**Platform:** Mac OS X 26.5.1 · Java 17.0.12  
**Tester:** sanskriti (run by the acceptance test program) · **Date:** 2026-12-05

## Preconditions

- Fresh database with the demo data (24 items; accounts admin1, jsmith, mlee).
- Clock set by the test program to 2026-12-07 08:30; it moves only where a step says so.
- Pickup window 30 minutes unless a step changes it.
- Recovery after a forced shutdown and the absence of partial updates are also proven by the JUnit tests DatabaseTransactionTest and CirculationServiceTest.

## Steps

| Step | Action | Expected | Actual | Result | Screenshot |
|---|---|---|---|---|---|
| 1 | Sign in as jsmith and reserve EQ-012 from 2026-12-08 10:00 to 12:00. | The reservation is created. | Equipment Reservation System - Equipment Catalog: Reservation R-1001 created: EQ-012 Chromebook Plus, 2026-12-08 10:00 to 2026-12-08 12:00. | PASS | [AT-10-01.png](screenshots/AT-10-01.png) |
| 2 | Sign out, sign in as admin1, click Settings…, enter 45 and click OK. | "Pickup window saved." is shown. | Equipment Reservation System - Equipment Catalog: Pickup window saved. | PASS | [AT-10-02.png](screenshots/AT-10-02.png) |
| 3 | Quit the application and start it again on the same database. Sign in as jsmith and open My Reservations. | The EQ-012 reservation is still there, with pick-up by 10:45 (the saved 45-minute window). | Equipment Reservation System - My Reservations: R-1001 · EQ-012 Chromebook Plus · 2026-12-08 10:00 · 2026-12-08 12:00 · 2026-12-08 10:45 · Active | PASS | [AT-10-03.png](screenshots/AT-10-03.png) |
| 4 | Sign out, sign in as admin1 and click Settings…. | The saved value 45 is shown. | Settings shows 45 | PASS | [AT-10-04.png](screenshots/AT-10-04.png) |
