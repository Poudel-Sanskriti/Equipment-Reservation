# AT-12 Performance

**Requirements:** NFR-03  
**Result:** PASS  
**Platform:** Mac OS X 26.5.1 · Java 17.0.12  
**Tester:** sanskriti (run by the acceptance test program) · **Date:** 2026-12-05

## Preconditions

- Fresh database with the demo data (24 items; accounts admin1, jsmith, mlee).
- Clock set by the test program to 2026-12-07 08:30; it moves only where a step says so.
- Pickup window 30 minutes unless a step changes it.
- A new database with the demo data plus generated data: 1000 items and 5000 reservations (five per item, never overlapping: three active in the coming days and two finished in the past), held by 1000 borrower accounts with at most 3 active reservations each.
- No windows are used; the test calls the same model operations the windows call, and times each run with System.nanoTime.
- Computer: Mac OS X 26.5.1 (aarch64), 8 CPU cores, 2048 MB max heap, Java 17.0.12 (Oracle Corporation).

## Steps

| Step | Action | Expected | Actual | Result | Screenshot |
|---|---|---|---|---|---|
| 1 | Create the data set in one transaction. | 1000 items and 5000 reservations | 1000 items and 5000 reservations, created in 134 ms | PASS | — |
| 2 | Run "Catalog search with availability" 20 times in a row (details below). | Each run finishes within 3 seconds. | min 36 ms, average 68 ms, max 131 ms | PASS | — |
| 3 | Run "Reservation check" 20 times in a row (details below). | Each run finishes within 3 seconds. | min 31 ms, average 33 ms, max 35 ms | PASS | — |

## Timings

### Catalog search with availability

| Run | Time (ms) | What it did |
|---|---|---|
| 1 | 130.6 | name "", period 2026-12-08 09:00 +2 h: 1000 of 1000 items listed, 1000 unavailable |
| 2 | 58.7 | name "laptop", period 2026-12-09 10:00 +2 h: 162 of 1000 items listed, 16 unavailable |
| 3 | 54.3 | name "unit 1", period 2026-12-10 11:00 +2 h: 101 of 1000 items listed, 101 unavailable |
| 4 | 42.9 | name "camera", category Projector, period 2026-12-11 12:00 +2 h: 0 of 1000 items listed, 0 unavailable |
| 5 | 113.1 | name "", period 2026-12-12 09:00 +2 h: 1000 of 1000 items listed, 1000 unavailable |
| 6 | 105.1 | name "", period 2026-12-08 10:00 +2 h: 1000 of 1000 items listed, 1000 unavailable |
| 7 | 47.3 | name "laptop", period 2026-12-09 11:00 +2 h: 162 of 1000 items listed, 16 unavailable |
| 8 | 37.0 | name "unit 1", category Projector, period 2026-12-10 12:00 +2 h: 16 of 1000 items listed, 1 unavailable |
| 9 | 49.0 | name "camera", period 2026-12-11 09:00 +2 h: 164 of 1000 items listed, 0 unavailable |
| 10 | 104.2 | name "", period 2026-12-12 10:00 +2 h: 1000 of 1000 items listed, 1000 unavailable |
| 11 | 100.8 | name "", period 2026-12-08 11:00 +2 h: 1000 of 1000 items listed, 1000 unavailable |
| 12 | 36.2 | name "laptop", category Projector, period 2026-12-09 12:00 +2 h: 0 of 1000 items listed, 0 unavailable |
| 13 | 43.1 | name "unit 1", period 2026-12-10 09:00 +2 h: 101 of 1000 items listed, 101 unavailable |
| 14 | 47.6 | name "camera", period 2026-12-11 10:00 +2 h: 164 of 1000 items listed, 0 unavailable |
| 15 | 101.4 | name "", period 2026-12-12 11:00 +2 h: 1000 of 1000 items listed, 1000 unavailable |
| 16 | 46.0 | name "", category Projector, period 2026-12-08 12:00 +2 h: 166 of 1000 items listed, 17 unavailable |
| 17 | 96.7 | name "laptop", period 2026-12-09 09:00 +2 h: 162 of 1000 items listed, 16 unavailable |
| 18 | 44.1 | name "unit 1", period 2026-12-10 10:00 +2 h: 101 of 1000 items listed, 101 unavailable |
| 19 | 50.4 | name "camera", period 2026-12-11 11:00 +2 h: 164 of 1000 items listed, 0 unavailable |
| 20 | 46.7 | name "", category Projector, period 2026-12-12 12:00 +2 h: 166 of 1000 items listed, 17 unavailable |


### Reservation check

| Run | Time (ms) | What it did |
|---|---|---|
| 1 | 32.5 | PERF-0101 2026-12-08 11:00 +2 h: rejected: overlaps an existing reservation |
| 2 | 34.0 | PERF-0138 2026-12-09 10:00 +2 h: created R-6001 |
| 3 | 32.6 | PERF-0175 2026-12-08 11:00 +2 h: rejected: overlaps an existing reservation |
| 4 | 32.8 | PERF-0212 2026-12-09 10:00 +2 h: created R-6002 |
| 5 | 32.9 | PERF-0249 2026-12-08 11:00 +2 h: rejected: overlaps an existing reservation |
| 6 | 32.8 | PERF-0286 2026-12-09 10:00 +2 h: created R-6003 |
| 7 | 33.5 | PERF-0323 2026-12-08 11:00 +2 h: rejected: overlaps an existing reservation |
| 8 | 32.6 | PERF-0361 2026-12-09 10:00 +2 h: created R-6004 |
| 9 | 31.0 | PERF-0397 2026-12-08 11:00 +2 h: rejected: overlaps an existing reservation |
| 10 | 31.7 | PERF-0434 2026-12-09 10:00 +2 h: created R-6005 |
| 11 | 31.1 | PERF-0471 2026-12-08 11:00 +2 h: rejected: overlaps an existing reservation |
| 12 | 32.9 | PERF-0508 2026-12-09 10:00 +2 h: created R-6006 |
| 13 | 31.8 | PERF-0545 2026-12-08 11:00 +2 h: rejected: overlaps an existing reservation |
| 14 | 33.9 | PERF-0582 2026-12-09 10:00 +2 h: created R-6007 |
| 15 | 31.3 | PERF-0619 2026-12-08 11:00 +2 h: rejected: overlaps an existing reservation |
| 16 | 34.5 | PERF-0656 2026-12-09 10:00 +2 h: created R-6008 |
| 17 | 31.1 | PERF-0693 2026-12-08 11:00 +2 h: rejected: overlaps an existing reservation |
| 18 | 34.4 | PERF-0730 2026-12-09 10:00 +2 h: created R-6009 |
| 19 | 31.6 | PERF-0767 2026-12-08 11:00 +2 h: rejected: overlaps an existing reservation |
| 20 | 32.0 | PERF-0804 2026-12-09 10:00 +2 h: created R-6010 |
