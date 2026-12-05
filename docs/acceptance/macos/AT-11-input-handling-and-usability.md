# AT-11 Input handling and usability

**Requirements:** NFR-02, NFR-04, FR-14  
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
| 1 | Click Sign In with an empty username. | "Username is required." is shown; the application keeps running. | Equipment Reservation System - Sign In: Username is required. | PASS | [AT-11-01.png](screenshots/AT-11-01.png) |
| 2 | Sign in as jsmith, enter Start 2026-12-08 10:00 with End empty, and click Search. | The error asks for both times and the End box is marked red. | Equipment Reservation System - Equipment Catalog: Enter both a start and an end time to check availability.; End box marked red, text kept: "" | PASS | [AT-11-02.png](screenshots/AT-11-02.png) |
| 3 | Enter Start "tomorrow" and End 2026-12-08 12:00, and click Search. | The error explains the format and the Start box is marked red, keeping the typed text. | Equipment Reservation System - Equipment Catalog: "tomorrow" is not a valid date and time. Use YYYY-MM-DD HH:mm.; Start box marked red, text kept: "tomorrow" | PASS | [AT-11-03.png](screenshots/AT-11-03.png) |
| 4 | Click Clear. | Both boxes are empty and no longer marked. | Start and End are empty and not marked | PASS | [AT-11-04.png](screenshots/AT-11-04.png) |
| 5 | Sign in as admin1, click Settings…, type "abc" and click OK. | "Enter a whole number of minutes." is shown; after closing it the settings box keeps "abc" for correction. | Pickup Settings: Enter a whole number of minutes. | PASS | [AT-11-05.png](screenshots/AT-11-05.png) |
| 6 | Close the error. | The settings box opens again with "abc" in it. | Settings box shows "abc" | PASS | [AT-11-06.png](screenshots/AT-11-06.png) |
| 7 | Click Cancel. | The catalog is still open; nothing was saved. | Equipment Reservation System - Equipment Catalog: Signed in as admin1 (Admin) | PASS | [AT-11-07.png](screenshots/AT-11-07.png) |
