# SHOULD Requirements Test Report

Verification date: 2026-12-11

## Official Requirement Source

No separate official SHOULD requirement table or task-specific requirement file was present in the repository. The requirement descriptions below reflect the supplied Task 6.01 and Task 6.02 requirements, with the proposal's implementation notes used as project context. Items marked "Implemented" have executable evidence; items marked "Partially implemented" have limitations documented below.

## Requirement Mapping

| SHOULD ID | Official description | Existing implementation | Missing functionality | Responsible components | Planned/implemented status |
|---|---|---|---|---|---|
| SHOULD-01 | Improve data persistence by using a database instead of relying only on local JSON storage. | JSON document storage in `Main` and `data/store.json`. | Replaceable database repository and JSON migration. | `DocumentRepository`, `SQLiteDocumentRepository`, `JsonDocumentRepository` | Implemented; JSON is an opt-in repository and legacy data is migrated to SQLite then removed from the old JSON path. |
| SHOULD-02 | Secure password hashing using Argon2id or bcrypt; never plaintext. | PBKDF2 compatibility hashing existed. | Dedicated bcrypt implementation and legacy migration. | `PasswordHasher`, `BcryptPasswordHasher`, `Pbkdf2PasswordHasher`, `Main` | Implemented |
| SHOULD-03 | Add HTTPS and CSRF protection; do not hardcode secrets or claim HTTPS unless tested. | HTTP server, role/session cookies, no CSRF route. | CSRF token flow and optional TLS server setup. | `CsrfProtection`, `Main`, `src/web/app.js` | CSRF implemented; PKCS12 HTTPS configuration exists but is not verified with a certificate. |
| SHOULD-04 | Secure sessions, expiration, protected routes, logout. | In-memory token map. | Expiring sessions and separated session management. | `SessionManager`, `InMemorySessionManager`, `Main` | Implemented |
| SHOULD-05 | Verified reset using email/SMS code, expiration, non-production exposure, interchangeable delivery. | Existing demo reset code was returned in an API response and had no expiry abstraction. | Expiring reset code service and delivery interface. | `ResetCodeService`, `InMemoryResetCodeService`, `NotificationDelivery`, `DemoNotificationDelivery` | Demo reset works via console logs; endpoint says no email/SMS is sent; no external delivery configured. |
| SHOULD-06 | Restrict staff provisioning to administrators. | Staff approval and role checks existed. | Keep authorization separated where possible and test. | `Main` role checks, staff/signup routes | Implemented |
| SHOULD-07 | Audit important activities with actor, action, time, affected record. | Existing activity list stored messages. | Dedicated replaceable audit interface and structured entries. | `AuditLogger`, `JsonAuditLogger`, `Main.activity` | Implemented |
| SHOULD-08 | Consent and privacy notices. | No explicit patient consent acknowledgement. | Require acknowledgement and record consent time. | Patient profile API and registration UI | Implemented |
| SHOULD-09 | Reliable backups, separate interface, verify success, avoid public routes. | No backup service. | SQLite backup file creation and verification. | `BackupService`, `DirectoryBackupService`, `/api/admin/backup` | Implemented creation/verification; restore not implemented |
| SHOULD-10 | Privacy/data minimization/access restrictions and Philippine-data-protection considerations. | Role checks and profile restrictions existed. | Documentation and access-review evidence. | `Main`, patient/staff routes, privacy notice | Partially implemented; no qualified legal review |
| SHOULD-11 | Waiting-time estimates from queue position and priority. | Frontend hardcoded 30 minutes per ahead position. | Server-side replaceable estimator. | `WaitingTimeEstimator`, `QueueWaitingTimeEstimator`, `Main`, `app.js` | Implemented |
| SHOULD-12 | Save and reload patient, appointment, and queue data using CSV without persisting authentication secrets. | SQLite document storage is authoritative. | Credential-free CSV snapshots, ID-based recovery merge, and safe invalid-file handling. | `CsvDataStorage`, `Main`, `CsvDataStorageTest` | Implemented; SQLite wins ID conflicts, and CSV restores only records missing from SQLite. |

## Implemented Classes and Interfaces

- `DocumentRepository`
- `JsonDocumentRepository`
- `SQLiteDocumentRepository`
- `CsvDataStorage`
- `PasswordHasher`
- `Pbkdf2PasswordHasher`
- `BcryptPasswordHasher`
- `SessionManager`
- `InMemorySessionManager`
- `CsrfProtection`
- `ResetCodeService`
- `InMemoryResetCodeService`
- `NotificationDelivery`
- `DemoNotificationDelivery`
- `AuditLogger`
- `JsonAuditLogger`
- `BackupService`
- `DirectoryBackupService`
- `WaitingTimeEstimator`
- `QueueWaitingTimeEstimator`

Modified components include `Main`, `src/web/app.js`, existing Java tests, and build usage.

## OOP Principles Demonstrated

- Encapsulation: session, reset-code, backup, audit, repository, and hashing state is held behind dedicated classes.
- Abstraction: interfaces separate storage, hashing, sessions, resets, auditing, backups, delivery, and estimation.
- Polymorphism: `Main` consumes interfaces such as `PasswordHasher`, `DocumentRepository`, and `WaitingTimeEstimator`.
- Interchangeability: SQLite/JSON repositories and PBKDF2/bcrypt implementations can be substituted without changing consumers.
- Separation of responsibilities: HTTP orchestration remains in `Main`, while security and infrastructure rules have dedicated implementations.
- Extensibility: waiting-time, reset delivery, storage, and password hashing can be replaced through constructors/interfaces.
- Existing inheritance remains unchanged.

## Test Results

| Suite | Actual result |
|---|---|
| Java compilation | PASS |
| CsvDataStorageTest | 15 passed, 0 failed |
| CoreClassesTest | 52 passed, 0 failed |
| ValidationTest | 10 passed, 0 failed |
| ClinicSystemTest | 29 passed, 0 failed |
| ShouldRequirementsTest | 23 passed, 0 failed |
| Console workflow | PASS |
| Focused live HTTP verification | 10 passed, 0 failed |

The live HTTP checks covered homepage, signup, CSRF token, consent required, consent accepted, 11:00 and 12:00 lunch slots, valid 08:00 slot, past date, and logout.

## Remaining Limitations

- HTTPS is not enabled or verified. The server remains HTTP for local development.
- External email/SMS delivery is not configured or claimed. `DemoNotificationDelivery` only records the limitation and does not send messages.
- Reset-code delivery is abstracted, but production credentials and provider configuration are not present.
- Backup creation and verification are implemented; backup restoration is not implemented or claimed.
- SQLite and bcrypt dependencies are local JAR files. The compile command must include `lib/*`.
- Philippine data-protection and privacy compliance require qualified legal/privacy review. This implementation documents minimization and access restrictions but does not claim compliance.
- The complete 33-scenario Task 5.04 HTTP report was not rerun during this Task 6.01 implementation.

## Final Code Review Addendum

Review date: 2026-12-11

- SQLite data persisted across an application restart; a patient login and appointment remained available after restart.
- The patient password in the isolated SQLite document was stored with a `bcrypt$` prefix and was not stored as plaintext.
- Password reset returned no `demoCode` field. The demo notification wrote an explicitly labeled demo code to the server console and stated that no external email/SMS was sent. A reset-code cycle completed with HTTP 200 and the replacement password successfully logged in.
- Anonymous CSRF access was rejected with HTTP 401. Protected patient and staff actions required valid session/CSRF state.
- Patient users were rejected from staff dashboard, staff account creation, and administrator backup routes with HTTP 403.
- A live appointment contained `estimatedWaitMinutes: 0` for the first queue entry. Unit verification also confirmed the queue estimator calculates priority waiting time from earlier appointments.
- An actual backup file was created under `backups/` and returned `verified=true` from the administrator API.
- SQLite audit entries contained `actor`, `action`, `affectedRecord`, and `time` fields.
- Compilation and all final suites passed: CoreClassesTest 52/52, ValidationTest 10/10, ClinicSystemTest 29/29, ShouldRequirementsTest 23/23, and console workflow PASS.
- Task 6.02 CSV tests passed 15/15, including separate-JVM SQLite restart and CSV recovery into a fresh SQLite database. Patient passwords, password hashes, and usernames were absent from the CSV snapshots.
- Fixed credential hardcoding: staff bootstrap accounts now use environment/system properties or random one-time passwords; startup emitted no fixed admin123/doctor123 literals.
- Fixed unsalted legacy password acceptance: passwords outside bcrypt/PBKDF2 formats are rejected.
- Fixed legacy staff role escalation: legacy `staff` records no longer select or persist Doctor/Admin roles during login.
- Fixed session exposure: HTTP binding is loopback-only, and session cookies add `Secure` when HTTPS/keystore mode is enabled.
- Fixed JSON data duplication: SQLite is the default source of truth; `Main.save()` no longer writes patient data to JSON, and a successfully imported legacy JSON file is deleted.
- Fixed reset response wording so it does not imply email/SMS delivery.
- Fixed the UI fallback estimate so it only renders a valid server-provided estimate.
- Backup verification now compares SHA-256 content hashes, and tests detect modified backup data.
- Confirmed the documented compile and application launch commands; homepage responded HTTP 200 on loopback.
- Frontend `node --check` was unavailable because Node.js is not installed in the audit environment.

### Security issues still incomplete

1. HTTPS is not enabled or tested against a real keystore/certificate. The server has opt-in PKCS12 HTTPS support and loopback binding, but local HTTP remains the verified runtime.
