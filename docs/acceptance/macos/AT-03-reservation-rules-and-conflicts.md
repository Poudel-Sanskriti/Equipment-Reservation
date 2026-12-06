# AT-03 Reservation rules and conflicts

**Requirements:** FR-08, FR-09, FR-10, FR-11, FR-13, FR-14, NFR-04  
**Result:** PASS  
**Platform:** Mac OS X 26.5.1 · Java 17.0.12  
**Tester:** sanskriti (run by the acceptance test program) · **Date:** 2026-12-05

## Preconditions

- Fresh database with the demo data (24 items; accounts admin1, jsmith, mlee).
- Clock set by the test program to 2026-12-07 08:30; it moves only where a step says so.
- Pickup window 30 minutes unless a step changes it.
- mlee has reservation R-1001 for EQ-004 from 2026-12-08 10:00 to 2026-12-08 12:00 (created by the test program before the steps).
- jsmith has reservation R-1003 for EQ-006 from 2026-12-08 10:00 to 2026-12-08 11:00 (created by the test program before the steps).
- jsmith has reservation R-1004 for EQ-007 from 2026-12-08 10:00 to 2026-12-08 11:00 (created by the test program before the steps).

## Steps

| Step | Action | Expected | Actual | Result | Screenshot |
|---|---|---|---|---|---|
| 1 | Sign in as jsmith, select EQ-004 Canon EOS R50 and click Reserve Selected…. | The Reserve Equipment form opens for EQ-004. | Reserve Equipment: EQ-004 - Canon EOS R50 | PASS | [AT-03-01.png](screenshots/AT-03-01.png) |
| 2 | Enter Start 2026-12-07 08:00 (in the past) and End 2026-12-07 10:00, and click Confirm Reservation. | "Start time cannot be in the past." is shown. | Reserve Equipment: Start time cannot be in the past. | PASS | [AT-03-02.png](screenshots/AT-03-02.png) |
| 3 | Enter Start 2026-12-08 12:00 and End 2026-12-08 11:00, and confirm. | "End time must be later than the start time." is shown and End is marked. | Reserve Equipment: End time must be later than the start time.; End box marked red, text kept: "2026-12-08 11:00" | PASS | [AT-03-03.png](screenshots/AT-03-03.png) |
| 4 | Enter Start "tomorrow" and confirm. | The error names the Start field and the format YYYY-MM-DD HH:mm; Start is marked; the text is kept. | Reserve Equipment: Start: "tomorrow" is not a valid date and time. Use YYYY-MM-DD HH:mm.; Start box marked red, text kept: "tomorrow" | PASS | [AT-03-04.png](screenshots/AT-03-04.png) |
| 5 | Enter Start 2026-12-08 10:00 and End 2026-12-16 10:00 (8 days), and confirm. | "A reservation can be at most 7 days long." is shown. | Reserve Equipment: A reservation can be at most 7 days long. | PASS | [AT-03-05.png](screenshots/AT-03-05.png) |
| 6 | Enter Start 2026-12-08 11:00 and End 2026-12-08 13:00 (overlaps mlee's reservation), and confirm. | The request is rejected: EQ-004 is already reserved from 2026-12-08 10:00 to 2026-12-08 12:00. | Reserve Equipment: EQ-004 is already reserved from 2026-12-08 10:00 to 2026-12-08 12:00. Choose a time that does not overlap. | PASS | [AT-03-06.png](screenshots/AT-03-06.png) |
| 7 | Enter Start 2026-12-08 12:00 and End 2026-12-08 14:00 (starts when mlee's ends), and confirm. | The reservation is created with a new ID and shown in the catalog. | Equipment Reservation System - Equipment Catalog: Reservation R-1002 created: EQ-004 Canon EOS R50, 2026-12-08 12:00 to 2026-12-08 14:00. | PASS | [AT-03-07.png](screenshots/AT-03-07.png) |
| 8 | Open My Reservations. | The new reservation is Active with its item, period and pick-up deadline. | Equipment Reservation System - My Reservations: R-1002 · EQ-004 Canon EOS R50 · 2026-12-08 12:00 · 2026-12-08 14:00 · 2026-12-08 12:30 · Active | PASS | [AT-03-08.png](screenshots/AT-03-08.png) |
| 9 | With 3 active reservations, select EQ-008, click Reserve Selected… and confirm 2026-12-08 10:00 to 12:00. | "You already have 3 active reservations (the maximum)." is shown. | Reserve Equipment: You already have 3 active reservations (the maximum). | PASS | [AT-03-09.png](screenshots/AT-03-09.png) |
| 10 | Close the form and select EQ-005 (non-operational). | Reserve Selected… is disabled and the details say why it can't be reserved. | Equipment Reservation System - Equipment Catalog: Can't be reserved: EQ-005 Nikon D3500 is non-operational.; Reserve Selected… is disabled | PASS | [AT-03-10.png](screenshots/AT-03-10.png) |
