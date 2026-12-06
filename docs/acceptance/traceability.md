# Requirement traceability

Each requirement, the JUnit test classes that check its business rules (package `test`), and the acceptance
test cases that check it through the windows.

| Requirement | Topic | JUnit tests | Acceptance tests |
|---|---|---|---|
| FR-01, FR-02 | Sign-in, roles, sign-out | SessionTest | AT-01 |
| FR-03 | Equipment data | EnumsTest, DomainSkeletonTest, RepositoriesTest | AT-02 |
| FR-04, FR-05 | Name search, category filter | ReservationSystemTest | AT-02 |
| FR-06, FR-07 | Availability for a period | AvailabilityTest, CatalogControllerTest | AT-02, AT-05, AT-06 |
| FR-08 | Start and end required, no past start, end after start | ReservationSystemTest, DomainSkeletonTest | AT-03 |
| FR-09 | Unusable items can't be reserved | ReservationSystemTest | AT-03, AT-09 |
| FR-10 | At most 7 days, at most 3 active | ReservationSystemTest | AT-03 |
| FR-11 | Overlap rule, back-to-back allowed | ReservationSystemTest, AvailabilityTest | AT-02, AT-03 |
| FR-12 | Concurrent requests | ConcurrentReservationTest | AT-04 |
| FR-13, FR-14 | Reservation record, clear explanation | ReservationSystemTest, DomainSkeletonTest | AT-03 |
| FR-15 | Pickup window setting | SettingsServiceTest, ExpirationTest, DatabaseSchemaTest | AT-05, AT-10, AT-11 |
| FR-16, FR-17 | When expiration runs; expired doesn't block | ExpirationTest, AvailabilityTest | AT-05 |
| FR-18 | Cancel own active reservation | CancellationHistoryTest | AT-06 |
| FR-19 | Borrower history with checkout and return times | CancellationHistoryTest, ReservationSystemTest | AT-06 |
| FR-20 to FR-23 | Equipment administration, Return to Service | EquipmentServiceTest, SqliteAdminStoreTest | AT-07 |
| FR-24 to FR-30 | Search, checkout, return, Damaged, overdue | CirculationServiceTest | AT-08 |
| FR-31 to FR-34 | Maintenance | CirculationServiceTest | AT-09 |
| FR-35, FR-36 | Records saved and kept after restart | RepositoriesTest, DatabaseSchemaTest, SqliteAdminStoreTest | AT-10 |
| FR-37 | No partial updates | DatabaseTransactionTest, RepositoriesTest, CirculationServiceTest | AT-10 |
| FR-38 | Startup expiration | ExpirationTest | AT-05 |
| FR-39 | Local time, format YYYY-MM-DD HH:mm | DateTimesTest, ReserveControllerTest | AT-03, AT-11 |
| NFR-01 | No partial transaction after a forced shutdown | DatabaseTransactionTest | AT-10 |
| NFR-02 | Invalid input doesn't crash or leave partial changes | DatabaseTransactionTest (rollback), DateTimesTest, ReservationSystemTest (rejected input) | AT-11 |
| NFR-03 | Performance (1,000 items, 5,000 reservations) | PerformanceTest (`./gradlew performanceTest`) | AT-12 |
| NFR-04 | Errors identify the field and keep the input | ReserveControllerTest, CatalogControllerTest, DateTimesTest | AT-03, AT-11 |
| NFR-05 | Package structure; model independent of view | MvcFrameworkTest | — |
| NFR-06 | Javadoc | Checked by `javadoc -Xdoclint:all -private` (0 warnings) | — |
| NFR-07 | JUnit coverage of the critical rules | All classes above | AT-04 |
| NFR-08 | Salted hashes, role checks in the model | PasswordHasherTest, SessionTest, SampleDataSeederTest, ReservationSystemTest | AT-01 |
| NFR-09 | Runs on macOS and Windows | — | All, on both platforms (`macos/`, `windows/`) |
