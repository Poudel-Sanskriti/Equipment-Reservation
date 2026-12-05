# AT-01 Sign-in and roles

**Requirements:** FR-01, FR-02, NFR-08  
**Result:** PASS  
**Platform:** Mac OS X 26.5.1 · Java 17.0.12  
**Tester:** sanskriti (run by the acceptance test program) · **Date:** 2026-12-05

## Preconditions

- Fresh database with the demo data (24 items; accounts admin1, jsmith, mlee).
- Clock set by the test program to 2026-12-07 08:30; it moves only where a step says so.
- Pickup window 30 minutes unless a step changes it.

## Steps

| Step | Action | Expected | Actual | Result | Screenshot |
|---|---|---|---|---|---|
| 1 | Start the application. | The Sign In window opens. | Equipment Reservation System - Sign In: Username | PASS | [AT-01-01.png](screenshots/AT-01-01.png) |
| 2 | Enter jsmith with the wrong password and click Sign In. | "Invalid username or password." is shown. | Equipment Reservation System - Sign In: Invalid username or password. | PASS | [AT-01-02.png](screenshots/AT-01-02.png) |
| 3 | Enter jsmith / password1 and click Sign In. | The catalog opens for the borrower, with My Reservations and no administrator buttons. | Equipment Reservation System - Equipment Catalog: Signed in as jsmith (Borrower); Equipment Reservation System - Equipment Catalog: My Reservations; No administrator buttons | PASS | [AT-01-03.png](screenshots/AT-01-03.png) |
| 4 | Click Sign out. | The Sign In window opens again. | Equipment Reservation System - Sign In: Username | PASS | [AT-01-04.png](screenshots/AT-01-04.png) |
| 5 | Sign in as admin1 / admin123. | The catalog opens with Equipment…, Checkout & Return…, Maintenance… and Settings…, and no Reserve button. | Equipment Reservation System - Equipment Catalog: Signed in as admin1 (Admin); Equipment Reservation System - Equipment Catalog: Checkout & Return…; Equipment Reservation System - Equipment Catalog: Settings…; No Reserve button | PASS | [AT-01-05.png](screenshots/AT-01-05.png) |
| 6 | Click Sign out. | The Sign In window opens; no administrator function is available. | Equipment Reservation System - Sign In: Username; Administrator buttons are gone | PASS | [AT-01-06.png](screenshots/AT-01-06.png) |
