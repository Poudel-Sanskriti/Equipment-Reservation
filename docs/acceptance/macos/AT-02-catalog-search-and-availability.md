# AT-02 Catalog search and availability

**Requirements:** FR-03, FR-04, FR-05, FR-06, FR-07, FR-16  
**Result:** PASS  
**Platform:** Mac OS X 26.5.1 · Java 17.0.12  
**Tester:** sanskriti (run by the acceptance test program) · **Date:** 2026-12-05

## Preconditions

- Fresh database with the demo data (24 items; accounts admin1, jsmith, mlee).
- Clock set by the test program to 2026-12-07 08:30; it moves only where a step says so.
- Pickup window 30 minutes unless a step changes it.
- mlee has reservation R-1001 for EQ-001 from 2026-12-08 10:00 to 2026-12-08 12:00 (created by the test program before the steps).

## Steps

| Step | Action | Expected | Actual | Result | Screenshot |
|---|---|---|---|---|---|
| 1 | Sign in as jsmith. | The catalog shows all 24 items with ID, name, category, condition and status. | Equipment Reservation System - Equipment Catalog: Showing 24 of 24 items | PASS | [AT-02-01.png](screenshots/AT-02-01.png) |
| 2 | Type "canon" in Name and click Search. | Only Canon EOS R50 is listed (case-insensitive, partial). | Equipment Reservation System - Equipment Catalog: Showing 1 of 24 items; Equipment Reservation System - Equipment Catalog: EQ-004 · Canon EOS R50 · Camera · Good · Operational · — | PASS | [AT-02-02.png](screenshots/AT-02-02.png) |
| 3 | Type "zzz" in Name and click Search. | "No equipment matches your search." is shown. | Equipment Reservation System - Equipment Catalog: No equipment matches your search. | PASS | [AT-02-03.png](screenshots/AT-02-03.png) |
| 4 | Click Clear and choose Category "Camera". | Only cameras are listed. | Equipment Reservation System - Equipment Catalog: EQ-004 · Canon EOS R50 · Camera · Good · Operational · —; No laptops listed | PASS | [AT-02-04.png](screenshots/AT-02-04.png) |
| 5 | Click Clear, enter Start 2026-12-08 11:00 and End 2026-12-08 13:00, and click Search. | EQ-001 shows Unavailable – reserved from 2026-12-08 10:00 to 2026-12-08 12:00; EQ-005 shows Unavailable – non-operational; free items show Available. | Equipment Reservation System - Equipment Catalog: EQ-001 · Dell Latitude 5440 · Laptop · Good · Operational · Unavailable – reserved from 2026-12-08 10:00 to 2026-12-08 12:00; Equipment Reservation System - Equipment Catalog: EQ-005 · Nikon D3500 · Camera · Damaged · Non-operational · Unavailable – non-operational; Equipment Reservation System - Equipment Catalog: EQ-002 · MacBook Air M2 · Laptop · Good · Operational · Available | PASS | [AT-02-05.png](screenshots/AT-02-05.png) |
| 6 | Change Start to 2026-12-08 12:00 (the existing reservation's end) and click Search. | EQ-001 shows Available (an end equal to a start is not an overlap). | Equipment Reservation System - Equipment Catalog: EQ-001 · Dell Latitude 5440 · Laptop · Good · Operational · Available | PASS | [AT-02-06.png](screenshots/AT-02-06.png) |
| 7 | Select EQ-005. | The details show its condition Damaged, status Non-operational and why it can't be reserved. | Equipment Reservation System - Equipment Catalog: Condition: Damaged   Status: Non-operational; Equipment Reservation System - Equipment Catalog: Can't be reserved: EQ-005 Nikon D3500 is non-operational. | PASS | [AT-02-07.png](screenshots/AT-02-07.png) |
