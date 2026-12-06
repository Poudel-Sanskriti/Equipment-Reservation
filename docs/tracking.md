# MoT Tracking Matrix

Thresholds: see `prompts/00_master_context.md` §6. 🟢 green · 🟡 yellow · 🔴 red.

**How the numbers were measured.** For each increment, its last commit was checked out again, the main and test
code were compiled, and the whole JUnit suite was run (JUnit 5.10). *Build* 🟢 means the code compiled; *Tests*
is passed/total at that commit. The concurrency test repeats 50 times, so from increment 13 on, those 50
repetitions count as 50 tests. Requirements are those listed in each increment's prompt in `prompts/`.

| Inc | Name | Date | Commit | Build | Tests (pass/total) | Requirements covered | Status | Notes |
|---|---|---|---|---|---|---|---|---|
| 01 | Project structure | 2026-10-29 | `2426780` | 🟢 | n/a | NFR-05 | ✅ | Packages + .gitkeep (no source code yet) |
| 02 | Gradle build | 2026-10-29 | `2426780` | 🟢 | 0/0 | NFR-09 (fatJar) | ✅ | Wrapper 8.14.3, Java 17, sqlite-jdbc 3.46.1.3, JUnit 5.10 |
| 03 | MVC framework | 2026-11-22 | `3778f75` | 🟢 | 9/9 | NFR-05, NFR-06 | ✅ | John Hunt pattern; first version `618e1ae` (2026-10-29, 6/6) |
| 04 ★ | Model skeleton | 2026-11-22 | `fb8e959` | 🟢 | 23/23 | NFR-05, NFR-06, API surface | ✅ | Enums `154f99e`, exceptions `0608952`, User/Equipment/Reservation `fb8e959` |
| 05 | Utilities | 2026-11-23 | `5d31b92` | 🟢 | 33/33 | FR-39, NFR-08 | ✅ | DateTimes `c18f396`; salted PBKDF2 password hashing `5d31b92` |
| 06 ★ | Database/transactions | 2026-11-23 | `ba67f9b` | 🟢 | 45/45 | FR-35 to FR-37, NFR-01, NFR-02 | ✅ | Schema with foreign keys `6066705`; transactions with rollback `ba67f9b` |
| 07 | Repositories | 2026-11-23 | `8ce9d47` | 🟢 | 61/61 | FR-35, SRS §4.10 | ✅ | Repositories `9d6b602`; demo data on first run `8ce9d47` |
| 08 | Session/auth | 2026-11-23 | `ae83dc7` | 🟢 | 69/69 | FR-01, FR-02, NFR-08 | ✅ | |
| 09 | Equipment admin | 2026-11-30 | `dfaeaaf` | 🟢 | 103/103 | FR-03, FR-20 to FR-23 | ✅ | Status edits blocked while checked out `7cf1105` (2026-12-05, 180/180) |
| 10 | Settings | 2026-11-30 | `dfaeaaf` | 🟢 | 103/103 | FR-15 (pickup window) | ✅ | |
| 11 | Catalog | 2026-11-24 | `413c21e` | 🟢 | 82/82 | FR-04 to FR-07, NFR-03 | ✅ | Name and category search 2026-11-24. Availability for a period (FR-06, FR-07) was missing until `a3b330d` (2026-12-05, 186/186), found by checking the code against the SRS; 🟡 until then |
| 12 ★ | Reservation rules | 2026-12-05 | `f113e50` | 🟢 | 112/112 | FR-08 to FR-11, FR-13, FR-14 | ✅ | Overlap check `413c21e` (2026-11-24); non-operational items `bcd22e6`; past start, 7 days, 3 active `f113e50` |
| 13 ★ | Concurrency | 2026-12-05 | `a0c8c7e` | 🟢 | 179/179 | FR-12, NFR-07 | ✅ | 50/50 repetitions with exactly one winner; also two Database objects on one file |
| 14 ★ | Expiration | 2026-12-05 | `fd30be4` | 🟢 | 121/121 | FR-15 to FR-17, FR-38 | ✅ | Startup sweep, 60-second timer, expiry before operations |
| 15 | Cancellation/history | 2026-12-05 | `fd8d183` | 🟢 | 127/127 | FR-18, FR-19, FR-24 | ✅ | Checkout and return times in History `6f44026` (2026-12-05, 187/187) |
| 16 ★ | Checkout/return | 2026-11-30 | `6aea9af` | 🟢 | 108/108 | FR-25 to FR-30 | ✅ | Damaged return makes the item non-operational; overdue list |
| 17 | Maintenance | 2026-11-30 | `6aea9af` | 🟢 | 108/108 | FR-31 to FR-34 | ✅ | Confirmation of affected reservations |
| 18 | Persistence tests | 2026-11-30 | `dfaeaaf` | 🟢 | 103/103 | FR-35 to FR-38, NFR-01, NFR-02 | ✅ | Transactions `ba67f9b`, repositories `8ce9d47`, reopen with saved settings `dfaeaaf`, startup expiration `fd30be4` |
| 19 ★ | Main/login/navigation | 2026-11-24 | `2dbbdc3` | 🟢 | 82/82 | FR-01, FR-02, FR-16, FR-38, NFR-04 | ✅ | Startup expiration in `Main` added with `fd30be4` (2026-12-05) |
| 20 | Catalog + reserve UI | 2026-11-24 | `2dbbdc3` | 🟢 | 82/82 | FR-04 to FR-14, FR-39, NFR-04 | ✅ | Details, sorting, quick durations `7d0069e`; period availability `a3b330d`; invalid field marked red `01e6e7a` (191/191) |
| 21 | My Reservations UI | 2026-11-24 | `2dbbdc3` | 🟢 | 82/82 | FR-18, FR-19 | ✅ | Cancel and History tab `fd8d183`; checkout and return times `6f44026` |
| 22 | Equipment + settings UI | 2026-11-30 | `8f64e68` | 🟢 | 103/103 | FR-15, FR-20 to FR-23, NFR-04 | ✅ | |
| 23 | Checkout/return UI | 2026-11-30 | `6aea9af` | 🟢 | 108/108 | FR-24 to FR-30 | ✅ | |
| 24 | Maintenance UI | 2026-11-30 | `6aea9af` | 🟢 | 108/108 | FR-31 to FR-34 | ✅ | |
| 25 | Performance | 2026-12-05 | `7bb42be` | 🟢 | 192/192 | NFR-03 | ✅ | Slowest search / reservation check: macOS 0.13 s / 0.035 s, Windows 0.47 s / 0.064 s (🟢 ≤ 1 s) |
| 26 | Acceptance tests | 2026-12-05 | `91d0edc` | 🟢 | 192/192 | SRS §7, all FR/NFR | ✅ | AT-01 to AT-12: 12/12 PASS on macOS (`7bb42be`) and 12/12 PASS on Windows 11 (`91d0edc`) |
| 27 | Final docs | 2026-12-06 | `3eb82af` | 🟢 | 192/192 | Professor deliverables 1–10 | 🟨 | Final UML and statecharts, README, architecture write-up, Javadoc (0 warnings) done; archive pending |

## Success metrics now

| Metric | Result | Zone |
|---|---|---|
| Build | Compiles at every increment's commit | 🟢 |
| JUnit pass rate | 100% at every increment; 192/192 now | 🟢 |
| Requirements with a passing test | Every FR and NFR has a JUnit test or an acceptance test ([traceability](acceptance/traceability.md)) | 🟢 |
| Concurrency test (FR-12), 50 repetitions | 50/50 with exactly one winner | 🟢 |
| NFR-03 search / reservation check (1,000 items, 5,000 reservations) | At worst: macOS 0.13 s / 0.035 s, Windows 0.47 s / 0.064 s | 🟢 |
| Acceptance tests (NFR-09: both platforms) | 12/12 on macOS and 12/12 on Windows | 🟢 |
