# AT-05 Expiration

**Requirements:** FR-15, FR-16, FR-17, FR-38  
**Result:** PASS  
**Platform:** Mac OS X 26.5.1 · Java 17.0.12  
**Tester:** sanskriti (run by the acceptance test program) · **Date:** 2026-12-05

## Preconditions

- Fresh database with the demo data (24 items; accounts admin1, jsmith, mlee).
- Clock set by the test program to 2026-12-07 08:30; it moves only where a step says so.
- Pickup window 30 minutes unless a step changes it.
- jsmith has reservation R-1002 for EQ-011 from 2026-12-07 10:00 to 2026-12-07 11:00 (created by the test program before the steps).

## Steps

| Step | Action | Expected | Actual | Result | Screenshot |
|---|---|---|---|---|---|
| 1 | Sign in as admin1, click Settings…, enter 0 and click OK. | An error says the pickup window must be between 1 and 1440 minutes. | Pickup Settings: Pickup window must be between 1 and 1440 minutes. | PASS | [AT-05-01.png](screenshots/AT-05-01.png) |
| 2 | Close the error, enter 1 and click OK. | "Pickup window saved." is shown (pickup window = 1 minute). | Equipment Reservation System - Equipment Catalog: Pickup window saved. | PASS | [AT-05-02.png](screenshots/AT-05-02.png) |
| 3 | Sign in as jsmith and reserve EQ-009 from 2026-12-07 09:00 to 2026-12-07 11:00. | The reservation is created. | Equipment Reservation System - Equipment Catalog: Reservation R-1001 created: EQ-009 TI-84 Plus CE, 2026-12-07 09:00 to 2026-12-07 11:00. | PASS | [AT-05-03.png](screenshots/AT-05-03.png) |
| 4 | Open My Reservations. | The reservation is Active, with pick-up by 2026-12-07 09:01 (start + 1 minute). | Equipment Reservation System - My Reservations: R-1001 · EQ-009 TI-84 Plus CE · 2026-12-07 09:00 · 2026-12-07 11:00 · 2026-12-07 09:01 · Active | PASS | [AT-05-04.png](screenshots/AT-05-04.png) |
| 5 | Leave the window open. The clock moves to 2026-12-07 09:02 and the application's once-a-minute expiration check runs while it is running. | Within a minute, the reservation leaves the Active tab without any click. | EQ-009 is no longer on the Active tab | PASS | [AT-05-05.png](screenshots/AT-05-05.png) |
| 6 | Open the History tab. | The reservation is listed as Expired. | Equipment Reservation System - My Reservations: R-1001 · EQ-009 TI-84 Plus CE · 2026-12-07 09:00 · 2026-12-07 11:00 · Expired · — · — | PASS | [AT-05-06.png](screenshots/AT-05-06.png) |
| 7 | Check availability of EQ-009 for 2026-12-07 09:30 to 10:30. | EQ-009 is Available: the expired reservation no longer blocks it. | Equipment Reservation System - Equipment Catalog: EQ-009 · TI-84 Plus CE · Calculator · Good · Operational · Available | PASS | [AT-05-07.png](screenshots/AT-05-07.png) |
| 8 | Quit the application. The clock moves to 2026-12-07 10:05, after EQ-011's pickup deadline. Start the application again on the same database and sign in as jsmith. | At startup the overdue reservation is marked Expired, and History shows it. | Equipment Reservation System - My Reservations: R-1002 · EQ-011 HP EliteBook 840 · 2026-12-07 10:00 · 2026-12-07 11:00 · Expired · — · — | PASS | [AT-05-08.png](screenshots/AT-05-08.png) |
