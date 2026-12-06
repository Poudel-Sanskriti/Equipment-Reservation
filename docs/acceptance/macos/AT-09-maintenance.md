# AT-09 Maintenance

**Requirements:** FR-31, FR-32, FR-33, FR-34  
**Result:** PASS  
**Platform:** Mac OS X 26.5.1 · Java 17.0.12  
**Tester:** sanskriti (run by the acceptance test program) · **Date:** 2026-12-05

## Preconditions

- Fresh database with the demo data (24 items; accounts admin1, jsmith, mlee).
- Clock set by the test program to 2026-12-07 08:30; it moves only where a step says so.
- Pickup window 30 minutes unless a step changes it.
- jsmith has reservation R-1001 for EQ-003 from 2026-12-07 09:00 to 2026-12-07 11:00 (created by the test program before the steps).

## Steps

| Step | Action | Expected | Actual | Result | Screenshot |
|---|---|---|---|---|---|
| 1 | Sign in as admin1 and click Maintenance…. | The Maintenance window opens with no open records. | Maintenance: Reason | PASS | [AT-09-01.png](screenshots/AT-09-01.png) |
| 2 | Choose EQ-003 Lenovo ThinkPad T14, type the reason "Screen flicker" and click Open Maintenance. | A Confirm Maintenance pop-up lists jsmith's active reservation R-1001. | Confirm Maintenance: R-1001 · jsmith · 2026-12-07 09:00 | PASS | [AT-09-02.png](screenshots/AT-09-02.png) |
| 3 | Click OK. | "Maintenance opened for EQ-003." is shown and the record is listed with its reason and start time. | Maintenance: Maintenance opened for EQ-003.; Maintenance: 1 · EQ-003 · Screen flicker · 2026-12-07 08:30 | PASS | [AT-09-03.png](screenshots/AT-09-03.png) |
| 4 | Click Open Maintenance again for EQ-003 and click OK. | Rejected: EQ-003 is under maintenance. | Maintenance: EQ-003 is under maintenance. | PASS | [AT-09-04.png](screenshots/AT-09-04.png) |
| 5 | Close the error and the window, then sign in as jsmith. | The catalog shows EQ-003 Unavailable – under maintenance, and R-1001 is still Active. | Equipment Reservation System - Equipment Catalog: EQ-003 · Lenovo ThinkPad T14 · Laptop · Fair · Operational · Unavailable – under maintenance | PASS | [AT-09-05.png](screenshots/AT-09-05.png) |
| 6 | Select EQ-003. | Reserve Selected… is disabled and the details say it is under maintenance. | Equipment Reservation System - Equipment Catalog: Can't be reserved: EQ-003 is under maintenance.; Reserve Selected… is disabled | PASS | [AT-09-06.png](screenshots/AT-09-06.png) |
| 7 | Open My Reservations. | R-1001 is still Active (maintenance keeps reservations). | Equipment Reservation System - My Reservations: R-1001 · EQ-003 Lenovo ThinkPad T14 · 2026-12-07 09:00 · 2026-12-07 11:00 · 2026-12-07 09:30 · Active | PASS | [AT-09-07.png](screenshots/AT-09-07.png) |
| 8 | Sign in as admin1. The clock moves to 09:05. In Checkout & Return, find R-1001 and click Check Out Selected. | Rejected: the item must be out of maintenance. | Checkout & Return: The item must be operational, out of maintenance, and available. | PASS | [AT-09-08.png](screenshots/AT-09-08.png) |
| 9 | Close the error and the window. Click Maintenance…, select the EQ-003 record and click Close Selected. | "Maintenance closed." is shown and the record leaves the list. | Maintenance: Maintenance closed. | PASS | [AT-09-09.png](screenshots/AT-09-09.png) |
| 10 | Close the window. In Checkout & Return, find R-1001 and click Check Out Selected. | R-1001 is checked out (the reservation survived maintenance). | Checkout & Return: R-1001 checked out at 2026-12-07 09:05. | PASS | [AT-09-10.png](screenshots/AT-09-10.png) |
