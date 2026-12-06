# AT-04 Concurrent requests

**Requirements:** FR-12, NFR-07  
**Result:** PASS  
**Platform:** Mac OS X 26.5.1 · Java 17.0.12  
**Tester:** sanskriti (run by the acceptance test program) · **Date:** 2026-12-05

## Preconditions

- Fresh database with the demo data (24 items; accounts admin1, jsmith, mlee).
- Clock set by the test program to 2026-12-07 08:30; it moves only where a step says so.
- Pickup window 30 minutes unless a step changes it.
- Two copies of the application run on the same database file, each with its own database connection, like two programs; jsmith uses the first and mlee the second.
- Exact simultaneity is proven by the JUnit test ConcurrentReservationTest (10 threads started together by a CountDownLatch, repeated 50 times: exactly one success every time).

## Steps

| Step | Action | Expected | Actual | Result | Screenshot |
|---|---|---|---|---|---|
| 1 | In both copies, sign in (jsmith in the first, mlee in the second), select EQ-010, click Reserve Selected… and enter 2026-12-08 10:00 to 2026-12-08 12:00. | Both Reserve Equipment forms are open for EQ-010 with the same period. | 2 Reserve Equipment forms open | PASS | [AT-04-01.png](screenshots/AT-04-01.png) |
| 2 | Click Confirm Reservation in both forms immediately one after the other. | Exactly one reservation is created; the other form shows that EQ-010 is already reserved. | 1 created, 1 rejected as already reserved | PASS | [AT-04-02.png](screenshots/AT-04-02.png) |
