# AT-06 Cancellation and history

**Requirements:** FR-18, FR-19  
**Result:** PASS  
**Platform:** Mac OS X 26.5.1 · Java 17.0.12  
**Tester:** sanskriti (run by the acceptance test program) · **Date:** 2026-12-05

## Preconditions

- Fresh database with the demo data (24 items; accounts admin1, jsmith, mlee).
- Clock set by the test program to 2026-12-07 08:30; it moves only where a step says so.
- Pickup window 30 minutes unless a step changes it.
- jsmith has reservation R-1001 for EQ-001 from 2026-12-08 10:00 to 2026-12-08 12:00 (created by the test program before the steps).
- jsmith has reservation R-1002 for EQ-002 from 2026-12-07 09:00 to 2026-12-07 11:00 (created by the test program before the steps).
- mlee has reservation R-1003 for EQ-003 from 2026-12-08 10:00 to 2026-12-08 12:00 (created by the test program before the steps).
- R-1002 was checked out at 2026-12-07 09:10 and returned at 10:40 by admin1; the clock is now 2026-12-07 10:40.

## Steps

| Step | Action | Expected | Actual | Result | Screenshot |
|---|---|---|---|---|---|
| 1 | Sign in as jsmith and open My Reservations. | The Active tab lists R-1001 for EQ-001. | Equipment Reservation System - My Reservations: R-1001 · EQ-001 Dell Latitude 5440 · 2026-12-08 10:00 · 2026-12-08 12:00 · 2026-12-08 10:30 · Active | PASS | [AT-06-01.png](screenshots/AT-06-01.png) |
| 2 | Click Cancel Selected Reservation without selecting a row. | "Select a reservation first." is shown. | Equipment Reservation System - My Reservations: Select a reservation first. | PASS | [AT-06-02.png](screenshots/AT-06-02.png) |
| 3 | Select R-1001 and click Cancel Selected Reservation. | A Cancel Reservation pop-up asks for confirmation. | Cancel Reservation: Cancel R-1001 for EQ-001 Dell Latitude 5440? | PASS | [AT-06-03.png](screenshots/AT-06-03.png) |
| 4 | Click No. | Nothing changes; the reservation is still Active. | Equipment Reservation System - My Reservations: R-1001 · EQ-001 Dell Latitude 5440 · 2026-12-08 10:00 · 2026-12-08 12:00 · 2026-12-08 10:30 · Active | PASS | [AT-06-04.png](screenshots/AT-06-04.png) |
| 5 | Click Cancel Selected Reservation again and click Yes. | "R-1001 cancelled." is shown and it leaves the Active tab. | Equipment Reservation System - My Reservations: R-1001 cancelled.; R-1001 is no longer on the Active tab | PASS | [AT-06-05.png](screenshots/AT-06-05.png) |
| 6 | Open the History tab. | History shows R-1001 Cancelled and R-1002 Completed with checkout 09:10 and return 10:40, and none of mlee's reservations. | Equipment Reservation System - My Reservations: R-1001 · EQ-001 Dell Latitude 5440 · 2026-12-08 10:00 · 2026-12-08 12:00 · Cancelled · — · —; Equipment Reservation System - My Reservations: R-1002 · EQ-002 MacBook Air M2 · 2026-12-07 09:00 · 2026-12-07 11:00 · Completed · 2026-12-07 09:10 · 2026-12-07 10:40; No other borrower's records | PASS | [AT-06-06.png](screenshots/AT-06-06.png) |
| 7 | Check availability of EQ-001 for 2026-12-08 10:00 to 12:00. | EQ-001 is Available again. | Equipment Reservation System - Equipment Catalog: EQ-001 · Dell Latitude 5440 · Laptop · Good · Operational · Available | PASS | [AT-06-07.png](screenshots/AT-06-07.png) |
