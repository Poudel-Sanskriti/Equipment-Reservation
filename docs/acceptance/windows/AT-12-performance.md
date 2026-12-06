# AT-12 Performance

**Requirements:** NFR-03  
**Result:** PASS  
**Platform:** Windows 11 10.0 · Java 23.0.1  
**Tester:** throw (run by the acceptance test program) · **Date:** 2026-12-05

## Preconditions

- Fresh database with the demo data (24 items; accounts admin1, jsmith, mlee).
- Clock set by the test program to 2026-12-07 08:30; it moves only where a step says so.
- Pickup window 30 minutes unless a step changes it.
- A new database with the demo data plus generated data: 1000 items and 5000 reservations (five per item, never overlapping: three active in the coming days and two finished in the past), held by 1000 borrower accounts with at most 3 active reservations each.
- No windows are used; the test calls the same model operations the windows call, and times each run with System.nanoTime.
- Computer: Windows 11 10.0 (amd64), 8 CPU cores, 4024 MB max heap, Java 23.0.1 (Oracle Corporation).

## Steps

| Step | Action | Expected | Actual | Result | Screenshot |
|---|---|---|---|---|---|
| 1 | Create the data set in one transaction. | 1000 items and 5000 reservations | 1000 items and 5000 reservations, created in 110 ms | PASS | — |
| 2 | Run "Catalog search with availability" 20 times in a row (details below). | Each run finishes within 3 seconds. | min 47 ms, average 143 ms, max 468 ms | PASS | — |
| 3 | Run "Reservation check" 20 times in a row (details below). | Each run finishes within 3 seconds. | min 38 ms, average 47 ms, max 64 ms | PASS | — |

## Timings

### Catalog search with availability

| Run | Time (ms) | What it did |
|---|---|---|
| 1 | 468.1 | name "", period 2026-12-08 09:00 +2 h: 1000 of 1000 items listed, 1000 unavailable |
| 2 | 94.0 | name "laptop", period 2026-12-09 10:00 +2 h: 162 of 1000 items listed, 16 unavailable |
| 3 | 80.3 | name "unit 1", period 2026-12-10 11:00 +2 h: 101 of 1000 items listed, 101 unavailable |
| 4 | 60.6 | name "camera", category Projector, period 2026-12-11 12:00 +2 h: 0 of 1000 items listed, 0 unavailable |
| 5 | 307.9 | name "", period 2026-12-12 09:00 +2 h: 1000 of 1000 items listed, 1000 unavailable |
| 6 | 257.1 | name "", period 2026-12-08 10:00 +2 h: 1000 of 1000 items listed, 1000 unavailable |
| 7 | 83.6 | name "laptop", period 2026-12-09 11:00 +2 h: 162 of 1000 items listed, 16 unavailable |
| 8 | 51.2 | name "unit 1", category Projector, period 2026-12-10 12:00 +2 h: 16 of 1000 items listed, 1 unavailable |
| 9 | 82.2 | name "camera", period 2026-12-11 09:00 +2 h: 164 of 1000 items listed, 0 unavailable |
| 10 | 269.4 | name "", period 2026-12-12 10:00 +2 h: 1000 of 1000 items listed, 1000 unavailable |
| 11 | 242.1 | name "", period 2026-12-08 11:00 +2 h: 1000 of 1000 items listed, 1000 unavailable |
| 12 | 46.7 | name "laptop", category Projector, period 2026-12-09 12:00 +2 h: 0 of 1000 items listed, 0 unavailable |
| 13 | 69.0 | name "unit 1", period 2026-12-10 09:00 +2 h: 101 of 1000 items listed, 101 unavailable |
| 14 | 83.1 | name "camera", period 2026-12-11 10:00 +2 h: 164 of 1000 items listed, 0 unavailable |
| 15 | 251.5 | name "", period 2026-12-12 11:00 +2 h: 1000 of 1000 items listed, 1000 unavailable |
| 16 | 93.0 | name "", category Projector, period 2026-12-08 12:00 +2 h: 166 of 1000 items listed, 17 unavailable |
| 17 | 82.7 | name "laptop", period 2026-12-09 09:00 +2 h: 162 of 1000 items listed, 16 unavailable |
| 18 | 66.1 | name "unit 1", period 2026-12-10 10:00 +2 h: 101 of 1000 items listed, 101 unavailable |
| 19 | 85.1 | name "camera", period 2026-12-11 11:00 +2 h: 164 of 1000 items listed, 0 unavailable |
| 20 | 90.4 | name "", category Projector, period 2026-12-12 12:00 +2 h: 166 of 1000 items listed, 17 unavailable |


### Reservation check

| Run | Time (ms) | What it did |
|---|---|---|
| 1 | 50.6 | PERF-0101 2026-12-08 11:00 +2 h: rejected: overlaps an existing reservation |
| 2 | 51.5 | PERF-0138 2026-12-09 10:00 +2 h: created R-6001 |
| 3 | 53.9 | PERF-0175 2026-12-08 11:00 +2 h: rejected: overlaps an existing reservation |
| 4 | 43.9 | PERF-0212 2026-12-09 10:00 +2 h: created R-6002 |
| 5 | 50.4 | PERF-0249 2026-12-08 11:00 +2 h: rejected: overlaps an existing reservation |
| 6 | 51.6 | PERF-0286 2026-12-09 10:00 +2 h: created R-6003 |
| 7 | 40.8 | PERF-0323 2026-12-08 11:00 +2 h: rejected: overlaps an existing reservation |
| 8 | 43.1 | PERF-0361 2026-12-09 10:00 +2 h: created R-6004 |
| 9 | 40.0 | PERF-0397 2026-12-08 11:00 +2 h: rejected: overlaps an existing reservation |
| 10 | 63.6 | PERF-0434 2026-12-09 10:00 +2 h: created R-6005 |
| 11 | 40.9 | PERF-0471 2026-12-08 11:00 +2 h: rejected: overlaps an existing reservation |
| 12 | 43.7 | PERF-0508 2026-12-09 10:00 +2 h: created R-6006 |
| 13 | 44.7 | PERF-0545 2026-12-08 11:00 +2 h: rejected: overlaps an existing reservation |
| 14 | 53.6 | PERF-0582 2026-12-09 10:00 +2 h: created R-6007 |
| 15 | 44.7 | PERF-0619 2026-12-08 11:00 +2 h: rejected: overlaps an existing reservation |
| 16 | 60.9 | PERF-0656 2026-12-09 10:00 +2 h: created R-6008 |
| 17 | 41.9 | PERF-0693 2026-12-08 11:00 +2 h: rejected: overlaps an existing reservation |
| 18 | 40.4 | PERF-0730 2026-12-09 10:00 +2 h: created R-6009 |
| 19 | 37.6 | PERF-0767 2026-12-08 11:00 +2 h: rejected: overlaps an existing reservation |
| 20 | 42.1 | PERF-0804 2026-12-09 10:00 +2 h: created R-6010 |
