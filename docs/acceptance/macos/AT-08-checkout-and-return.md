# AT-08 Checkout and return

**Requirements:** FR-24, FR-25, FR-26, FR-27, FR-28, FR-29, FR-30  
**Result:** PASS  
**Platform:** Mac OS X 26.5.1 · Java 17.0.12  
**Tester:** sanskriti (run by the acceptance test program) · **Date:** 2026-12-05

## Preconditions

- Fresh database with the demo data (24 items; accounts admin1, jsmith, mlee).
- Clock set by the test program to 2026-12-07 08:30; it moves only where a step says so.
- Pickup window 30 minutes unless a step changes it.
- jsmith has reservation R-1001 for EQ-001 from 2026-12-07 09:00 to 2026-12-07 11:00 (created by the test program before the steps).
- mlee has reservation R-1002 for EQ-002 from 2026-12-07 09:00 to 2026-12-07 10:00 (created by the test program before the steps).

## Steps

| Step | Action | Expected | Actual | Result | Screenshot |
|---|---|---|---|---|---|
| 1 | Sign in as admin1, click Checkout & Return…, type jsmith and click Find. | R-1001 is listed as Active with its pick-up deadline 2026-12-07 09:30. | Checkout & Return: R-1001 · jsmith · EQ-001 Dell Latitude 5440 · 2026-12-07 09:00 · 2026-12-07 09:30 · Active | PASS | [AT-08-01.png](screenshots/AT-08-01.png) |
| 2 | At 08:30, select R-1001 and click Check Out Selected. | Rejected: "Pickup starts at 2026-12-07 09:00." | Checkout & Return: Pickup starts at 2026-12-07 09:00. | PASS | [AT-08-02.png](screenshots/AT-08-02.png) |
| 3 | Close the error. The clock moves to 09:05; click Check Out Selected again. | R-1001 is checked out at 2026-12-07 09:05. | Checkout & Return: R-1001 checked out at 2026-12-07 09:05. | PASS | [AT-08-03.png](screenshots/AT-08-03.png) |
| 4 | Open the Return tab. | R-1001 is listed as an open checkout with its scheduled end 11:00. | Checkout & Return: R-1001 · jsmith · EQ-001 Dell Latitude 5440 · 2026-12-07 09:05 · 2026-12-07 11:00 | PASS | [AT-08-04.png](screenshots/AT-08-04.png) |
| 5 | The clock moves to 11:30. Open the Overdue tab and click Refresh. | R-1001 is overdue by 0 h 30 min, with borrower, item and scheduled end. | Checkout & Return: R-1001 · jsmith · EQ-001 Dell Latitude 5440 · 2026-12-07 11:00 · 0 h 30 min | PASS | [AT-08-05.png](screenshots/AT-08-05.png) |
| 6 | Open the Checkout tab, choose All statuses, type mlee and click Find; select R-1002 (pick-up deadline 09:30 has passed) and click Check Out Selected. | Rejected: "Reservation R-1002 has expired." | Checkout & Return: Reservation R-1002 has expired. | PASS | [AT-08-06.png](screenshots/AT-08-06.png) |
| 7 | Close the error, open the Return tab, select R-1001, choose Damaged and click Record Return. | A Damaged Return pop-up warns the item will be marked Non-operational. | Damaged Return: The item will be marked Non-operational. Record return? | PASS | [AT-08-07.png](screenshots/AT-08-07.png) |
| 8 | Click OK. | R-1001 is returned at 2026-12-07 11:30 and leaves the open checkouts. | Checkout & Return: R-1001 returned at 2026-12-07 11:30. | PASS | [AT-08-08.png](screenshots/AT-08-08.png) |
| 9 | Click Close. | The catalog shows EQ-001 Damaged and Non-operational. | Equipment Reservation System - Equipment Catalog: EQ-001 · Dell Latitude 5440 · Laptop · Damaged · Non-operational · — | PASS | [AT-08-09.png](screenshots/AT-08-09.png) |
