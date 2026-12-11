# Task 6.03 – Business Rules Test Report

## Scope and approach

Reviewed the Java implementation, current executable test suites, clinic proposal,
and SHOULD requirement mapping in
[`SHOULD_REQUIREMENTS_TEST_REPORT.md`](./SHOULD_REQUIREMENTS_TEST_REPORT.md).
The repository does not contain a separate official SHOULD requirements table;
the 12 SHOULD entries below are the implemented entries documented in that report.

The project uses standalone Java test classes with explicit assertions, not a
third-party test framework. Tests use future-relative dates, an ephemeral
loopback HTTP server, isolated SQLite/CSV directories, and a separate JVM for
the legacy JSON migration check. No production source or production data is
modified by the new tests.

## Identified rule and policy families

The 21 families below group the implemented behaviors by the rule boundary
being verified. “Expected behavior” describes the current implementation; the
tests do not impose new business behavior.

| # | Rule or policy family | Expected behavior | Test class(es) |
|---:|---|---|---|
| 1 | User fields and role values | Required user fields are nonblank; null and unsupported role values are rejected. | `CoreClassesTest` |
| 2 | Medical service, clinic staff, and doctor invariants | Required names and staff/doctor identifiers are validated; staff role constraints are preserved. | `CoreClassesTest` |
| 3 | Patient category factory and queue priority | Supported categories produce the matching patient subtype; pregnant, senior, and PWD categories receive priority 1, regular and guardian categories priority 0. | `CoreClassesTest` |
| 4 | Patient profile and record relationships | Profile fields are required; appointment ownership is enforced; record/history links avoid duplicate entries. | `CoreClassesTest`, `BusinessRulesTest` |
| 5 | Standard schedule dates | The default schedule rejects weekends, past dates/times, and null date/time values. | `ClinicSystemTest`, `BusinessRulesTest` |
| 6 | Standard schedule hours and slots | The default policy accepts configured one-hour starts from 08:00 through 16:00, rejects out-of-hours starts and lunch-overlapping slots, and validates configuration input. | `ClinicSystemTest`, `CoreClassesTest`, `BusinessRulesTest` |
| 7 | Schedule variants and selection | Extended-hours, Saturday, and Sunday schedule implementations enforce their own operating windows; a policy is selected through the existing configuration factory. | `BusinessRulesTest` |
| 8 | Appointment status lifecycle | Appointment transitions, cancellation/no-show/reassignment restrictions, completion state, invalid operations, and queue-state prerequisites are enforced. | `CoreClassesTest`, `BusinessRulesTest` |
| 9 | Appointment/queue/patient relationships | Queue entries must match their appointment's patient; appointments reject conflicting queue or patient assignments. | `CoreClassesTest`, `BusinessRulesTest` |
| 10 | Queue entry invariants and position | Queue numbers must be positive, positions nonnegative, status nonnull, and estimate nonblank; position zero is valid. | `CoreClassesTest`, `BusinessRulesTest` |
| 11 | Queue lifecycle | Waiting entries can enter checking, be marked no-show/cancelled, and checking entries can complete; terminal/invalid transitions are rejected. | `CoreClassesTest`, `BusinessRulesTest` |
| 12 | Queue selection and ordering | Only Waiting appointments are selected; priority sorts first, then positive queue number, creation time, and ID break ties. | `BusinessRulesTest` |
| 13 | Waiting-time estimation | Only earlier Waiting/Checking appointments on the same date count; queue position and target priority determine the estimate, including custom estimator parameters. | `ShouldRequirementsTest`, `BusinessRulesTest` |
| 14 | Role normalization and route access | Anonymous requests are unauthenticated; patient and staff routes are role-restricted; staff can view cross-patient appointments, patients only their own; only admins provision staff accounts. | `ClinicSystemTest`, `BusinessRulesTest` |
| 15 | Account field validation | Valid account fields are accepted; malformed names, usernames, email, mobile, short passwords, and mismatched confirmations are rejected. | `ValidationTest` |
| 16 | Patient registration and consent | Patient registration requires explicit consent; ages 0 and 130 are accepted while 131 is rejected; accepted profile data records consent and category priority. | `BusinessRulesTest` |
| 17 | Booking, cancellation, and reassignment | Booking requires a registered patient and available unoccupied slot; patients can cancel only their own Waiting appointment; a released cancelled/no-show slot can be reassigned to a named walk-in. | `BusinessRulesTest` |
| 18 | Clinic workflow lifecycle | Workflow initialization is single-use; staff view requires initialization; call-next precedes completion, and completed history is retained. | `BusinessRulesTest` |
| 19 | Password, session, reset-code, and CSRF controls | Password hashes verify without accepting plaintext legacy values; sessions/reset codes expire or invalidate; mutating authenticated routes reject missing CSRF tokens. | `ClinicSystemTest`, `ShouldRequirementsTest`, `BusinessRulesTest` |
| 20 | Repository persistence and legacy migration | SQLite and JSON repositories reload saved records; an existing JSON store is imported into SQLite and removed only after migration. | `ShouldRequirementsTest`, `BusinessRulesTest` |
| 21 | Audit, backup, and CSV persistence | Audit events have actor/action/record/time; backups verify contents; CSV preserves record links/statuses, excludes credentials, and safely skips/preserves damaged records. | `ShouldRequirementsTest`, `CsvDataStorageTest` |

### SHOULD requirement mapping

| SHOULD | Tested behavior and responsible class |
|---|---|
| SHOULD-01 | SQLite/JSON repository round trips and legacy JSON-to-SQLite migration — `ShouldRequirementsTest`, `BusinessRulesTest`. |
| SHOULD-02 | Bcrypt/PBKDF2 hashing, verification, wrong-password rejection, and unsalted legacy rejection — `ShouldRequirementsTest`, `ClinicSystemTest`. |
| SHOULD-03 | CSRF token validation and protected mutation routes — `ShouldRequirementsTest`, `BusinessRulesTest`. HTTPS certificate/handshake behavior is not claimed as tested. |
| SHOULD-04 | Session creation, expiry, logout invalidation, and protected route access — `ShouldRequirementsTest`, `BusinessRulesTest`. |
| SHOULD-05 | Reset-code acceptance, expiration, and invalidation — `ShouldRequirementsTest`. No external email/SMS delivery is configured. |
| SHOULD-06 | Patient/doctor/admin authorization and administrator-only staff account creation — `ClinicSystemTest`, `BusinessRulesTest`. |
| SHOULD-07 | Audit actor, action, affected record, and timestamp — `ShouldRequirementsTest`. |
| SHOULD-08 | Consent-required patient registration, consent recording, and age boundary — `BusinessRulesTest`. |
| SHOULD-09 | Backup creation/content verification and detection of modified backup data — `ShouldRequirementsTest`. |
| SHOULD-10 | Patient record visibility, patient-only appointment filtering, staff access, and credential minimization in route responses — `BusinessRulesTest`. |
| SHOULD-11 | Queue-position/date/status/priority estimator behavior — `ShouldRequirementsTest`, `BusinessRulesTest`. |
| SHOULD-12 | CSV round trip, relationships/status, credential exclusion, repeated-import behavior, damaged-file preservation, and separate-process recovery — `CsvDataStorageTest`. |

## New test files

- [`BusinessRulesTest.java`](../../src/test/BusinessRulesTest.java) — 88 focused checks covering schedule boundaries, appointment and queue transitions, priority/order, estimates, patient/staff HTTP permissions, consent, booking/cancellation/reassignment, workflow lifecycle, repository migration, and policy extensibility.
- [`TestOnlyAppointmentSlotPolicy.java`](../../src/test/TestOnlyAppointmentSlotPolicy.java) — a separate test-scope Wednesday 18:00 schedule implementation; no production implementation was edited.

## Extensibility evidence

`TestOnlyAppointmentSlotPolicy` is compiled from `src/test` and implements the
existing `AppointmentSlotPolicy` interface. The tests set
`appointment.slot.policy` to its class name before `Main` initializes, resolve
it through `AppointmentSlotPolicies.createConfigured()`, verify that the
configured `Main` policy and `Main.validSlot` accept Wednesday at 18:00, and
verify that an `Appointment` enforces the injected test policy. The same test
also confirms the existing default weekday policy still accepts its regular
08:00 slot and rejects 18:00. No `src/java` file was changed.

## Actual verification results

Compilation command:

```powershell
$out = Join-Path $env:TEMP 'queueless-task603-classes'
New-Item -ItemType Directory -Force $out | Out-Null
javac -encoding UTF-8 -cp "lib\sqlite-jdbc-3.46.1.3.jar;lib\slf4j-api-2.0.16.jar;lib\jbcrypt-0.4.jar" -d $out src\java\*.java src\test\*.java
```

Compilation completed successfully on OpenJDK 25.0.2. The compiler reported
existing unchecked-operation notes; it reported no errors.

| Suite | Result |
|---|---:|
| `BusinessRulesTest` (new) | 88 passed, 0 failed |
| `CoreClassesTest` | 52 passed, 0 failed |
| `ValidationTest` | 10 passed, 0 failed |
| `ClinicSystemTest` | 29 passed, 0 failed |
| `ShouldRequirementsTest` | 23 passed, 0 failed |
| `CsvDataStorageTest` | 15 passed, 0 failed |
| **Total** | **217 passed, 0 failed** |

All five pre-existing regression suites passed (129/129). The new test suite
passed (88/88). SQLite emitted the driver's expected SLF4J-provider/native
access warnings in this JDK; no test failed as a result.

## Limitations

- HTTPS has not been exercised against a PKCS12 certificate; only the
  implemented CSRF and loopback HTTP route behavior was tested.
- Password reset notification remains the documented demo adapter; no external
  email/SMS provider was exercised.
- This is automated verification of the implemented prototype rules, not a
  production security/privacy or legal-compliance certification.
