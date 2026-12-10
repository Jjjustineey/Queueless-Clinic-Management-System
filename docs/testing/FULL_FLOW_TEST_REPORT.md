# Task 5.04 - Full Flow Test Report

## Testing Objectives

Test the implemented application end to end, verify all Must requirements found in the repository, exercise validation and role boundaries, execute existing test suites, and document executed evidence and defects.

## Testing Environment

- Operating system: Windows
- Java: OpenJDK 25.0.2
- Application: Java built-in HTTP server, web UI, console workflow
- Test data: isolated `test-store.json` session file
- HTTP port: 18080
- Source baseline: repository clean before testing

## Must Requirements

1. Patient account registration, login, and logout.
2. Patient profile and record management.
3. Patient category and priority support.
4. Medical-service selection.
5. Appointment booking with Monday-Friday, 8:00 AM-5:00 PM, one-hour slots.
6. Official lunch-break rejection from 11:00 AM-1:00 PM. The implementation and UI were corrected during verification.
7. Weekend, past-date, malformed-date, and invalid-time rejection.
8. Appointment double-booking/occupied-slot prevention.
9. Patient appointment history and active appointment visibility.
10. Appointment cancellation and repeated-cancellation protection.
11. Queue entry creation and queue status monitoring.
12. Queue Checking, Completed, and No-Show statuses.
13. Re-Assign only for Cancelled or No-Show appointments.
14. Walk-in patient registration.
15. Staff and doctor operations.
16. Admin/doctor/patient role restrictions.
17. Staff account creation authorization.
18. Password verification and account-field validation.
19. Safe handling of missing records and invalid operations.

## Test Execution Summary

| Suite | Executed checks | PASS | FAIL |
|---|---:|---:|---:|
| CoreClassesTest | 52 | 52 | 0 |
| ValidationTest | 10 | 10 | 0 |
| ClinicSystemTest | 29 | 29 | 0 |
| Live HTTP full-flow script | 33 scenarios | 33 | 0 |
| ClinicConsole full-flow run | 1 workflow | 1 | 0 |
| Additional permission/missing-record verification | 12 scenarios | 12 | 0 |
| **Total** | **137** | **137** | **0** |

## Test Cases

| Test case ID | Feature / requirement | Test scenario | Test input | Expected result | Actual result | Status | Evidence |
|---|---|---|---|---|---|---|---|
| TC-001 | Application startup | Open homepage | `http://localhost:18080/` | Homepage responds successfully | HTTP 200 | PASS | Live HTTP output: `GET_HOME=200` |
| TC-002 | Authentication | Access protected patient route anonymously | GET patient profile | Login required | HTTP 401 | PASS | Live HTTP output: `ANON_PROFILE=401` |
| TC-003 | Patient registration | Register a valid patient | Test Patient / test_patient / valid fields | Patient account created | HTTP 200; patient role returned | PASS | `SIGNUP=200` |
| TC-004 | Duplicate registration | Repeat the same account | Existing email, mobile, and username | Conflict returned | HTTP 409 | PASS | `DUPLICATE=409` |
| TC-005 | Invalid login | Enter wrong password | Wrong password | Login rejected | HTTP 401 | PASS | `BAD_LOGIN=401` |
| TC-006 | Booking prerequisite | Book before registration | Valid appointment fields | Registration required | HTTP 400 | PASS | `BOOK_BEFORE_PROFILE=400` |
| TC-007 | Patient validation | Empty fields and negative age | Age -1; blank sex/category | Invalid input rejected | HTTP 400 | PASS | `PROFILE_INVALID=400` |
| TC-008 | Patient profile | Save valid registration | Age 30; Female; Regular Patient | Profile saved | HTTP 200 | PASS | `PROFILE_VALID=200` |
| TC-009 | Weekend limits | Saturday appointment | 2026-12-12, 08:00 | Rejected | HTTP 400 | PASS | `INVALID_SLOT_2026-12-12_08:00=400` |
| TC-010 | Past-date limits | Past weekday appointment | 2026-12-09, 08:00 | Rejected | HTTP 400 | PASS | `INVALID_SLOT_2026-12-09_08:00=400` |
| TC-011 | Lunch restriction | Appointment at the 11:00 start of lunch | 2027-01-04, 11:00 | Rejected | HTTP 400 | PASS | `INVALID_SLOT_2027-01-04_11:00=400` |
| TC-011A | Lunch restriction | Appointment at 12:00 | 2026-12-14, 12:00 | Rejected | HTTP 400 | PASS | Live HTTP output: `INVALID_SLOT_2026-12-14_12:00=400` |
| TC-012 | Operating hours | Appointment outside closing hours | 2027-01-04, 17:00 | Rejected | HTTP 400 | PASS | `INVALID_SLOT_2027-01-04_17:00=400` |
| TC-013 | Slot limits | Appointment on half-hour | 2027-01-04, 08:30 | Rejected | HTTP 400 | PASS | `INVALID_SLOT_2027-01-04_08:30=400` |
| TC-014 | Malformed date | Invalid date string | `bad-date`, 08:00 | Rejected | HTTP 400 | PASS | `INVALID_SLOT_bad-date_08:00=400` |
| TC-015 | Valid appointment | Book configured slot | 2027-01-04, 08:00, General Consultation | Appointment and queue created | HTTP 200 | PASS | `VALID_BOOK=200` |
| TC-016 | Fully occupied slot | Second patient uses same slot | 2027-01-04, 08:00 | HTTP 409 conflict | HTTP 409 | PASS | `OCCUPIED_SLOT=409` |
| TC-017 | Patient second valid slot | Separate booked slot | 2027-01-05, 09:00, Pediatrics | Appointment created | HTTP 200 | PASS | `SECOND_VALID_BOOK=200` |
| TC-018 | Appointment cancellation | Cancel waiting appointment | Valid appointment ID | Status Cancelled | HTTP 200 | PASS | `CANCEL=200` |
| TC-019 | Repeated cancellation | Cancel already cancelled appointment | Same appointment ID | Operation rejected | HTTP 400 | PASS | `CANCEL_REPEAT=400` |
| TC-020 | No-Show transition | Mark waiting appointment No-Show | Valid waiting appointment ID | Status No-Show | HTTP 200 | PASS | `NO_SHOW=200` |
| TC-021 | Re-Assign | Reassign a No-Show slot | Reassigned Walk-in, PWD | New walk-in record created | HTTP 200 | PASS | `REASSIGN=200` |
| TC-022 | Queue Checking | Staff moves appointment to Checking | Second patient appointment ID | Status Checking | HTTP 200 | PASS | `CHECKING=200` |
| TC-023 | Queue Completion | Staff completes Checking appointment | Second patient appointment ID | Status Completed | HTTP 200 | PASS | `COMPLETE=200` |
| TC-024 | Admin login | Log in demo admin | admin@clinic.local / admin123 | Admin session | HTTP 200 | PASS | `ADMIN_LOGIN=200` |
| TC-025 | Role restriction | Staff dashboard access | Admin session | Dashboard returned | HTTP 200 | PASS | `STAFF_DASHBOARD=200` |
| TC-026 | Staff patient records | Retrieve patient directory | Admin session | Patient list returned | HTTP 200 | PASS | `STAFF_PATIENTS=200` |
| TC-027 | Walk-in registration | Add walk-in patient | Walk In / General Consultation | Queue record created | HTTP 200 | PASS | `WALKIN=200` |
| TC-028 | Staff queue | Retrieve queue | Admin session | Appointment list returned | HTTP 200 | PASS | `STAFF_QUEUE=200` |
| TC-029 | Call next | Call first waiting patient | Admin staff action | Highest-priority waiting appointment becomes Checking | HTTP 200 | PASS | `CALL_NEXT=200` |
| TC-030 | Account validation suite | Empty, short, invalid, mismatch fields | Existing ValidationTest matrix | Invalid fields rejected; valid fields accepted | 10/10 PASS | PASS | ValidationTest output |
| TC-031 | Core models | User, Patient, Staff, Doctor, Appointment, Queue, Record | 52 model assertions | Invalid constructors and transitions rejected safely | 52/52 PASS | PASS | CoreClassesTest output |
| TC-032 | Role and schedule suite | Roles, passwords, weekdays, times | 29 system assertions | 29/29 PASS | PASS | ClinicSystemTest output |
| TC-033 | Console main flow | Run complete console sequence | Choices 1,2,3,4,2,5 | Registration, booking, staff view, call, complete, exit | Completed successfully | PASS | Console output showed A001 COMPLETED |
| TC-034 | Doctor permission | Doctor logs in and opens staff dashboard | Demo doctor credentials | Doctor staff access succeeds | HTTP 200 | PASS | `DOCTOR_LOGIN=200`; `DOCTOR_DASHBOARD=200` |
| TC-035 | Patient staff denial | Patient requests staff dashboard | Patient session | Staff access denied | HTTP 403 | PASS | `PATIENT_STAFF_DENIED=403` |
| TC-036 | Missing appointment cancellation | Cancel nonexistent appointment | `id=not-a-real-id` | HTTP 404, record unchanged | HTTP 404 | PASS | `PATIENT_CANCEL_NONEXISTENT=404` |
| TC-037 | Missing appointment action | Apply staff action to nonexistent appointment | `id=not-a-real-id` | HTTP 404, record unchanged | HTTP 404 | PASS | `STAFF_ACTION_NONEXISTENT=404` |
| TC-038 | Empty walk-in name | Staff registers blank walk-in | Blank full name | HTTP 400 | HTTP 400 | PASS | `STAFF_WALKIN_EMPTY=400` |
| TC-039 | Unauthorized staff signup | Doctor attempts to create staff account | Doctor authorization credentials | HTTP 403 | HTTP 403 | PASS | `DOCTOR_STAFF_SIGNUP_UNAUTHORIZED=403` |
| TC-040 | Authorized staff signup | Admin authorizes doctor account creation | Admin credentials plus valid doctor fields | Doctor account created | HTTP 200 | PASS | `ADMIN_AUTHORIZED_STAFF_SIGNUP=200` |
| TC-041 | Reassign restriction | Reassign completed appointment | Completed appointment ID | Reassign rejected | HTTP 400 | PASS | `REASSIGN_Completed=400` |
| TC-042 | Logout | Patient logs out | Patient session | Logout succeeds | HTTP 200 | PASS | `PATIENT_LOGOUT=200` |

## Defects Discovered

Three defects were discovered and fixed:

1. **DEF-001 - `ValidationTest.java` UTF-8 BOM prevents compilation.** Fixed by removing the BOM.
2. **DEF-002 - Past weekday dates were accepted by appointment validation.** Fixed in `Main.validSlot` and `ClinicSchedule.isAvailable`, including same-day past-time rejection.
3. **DEF-003 - Official lunch-break and slot mismatch.** Official project documents specify 11:00 AM-1:00 PM and starts at 8:00, 9:00, 10:00, 1:00, 2:00, 3:00, and 4:00. The default implementation and UI previously used 12:00-1:00 PM and offered 11:00. The default schedule, UI, and tests were corrected.

No additional defects were identified during executed tests.

## Overall Testing Summary

- Application compiled successfully.
- All existing test suites executed successfully after defect fixes.
- Live HTTP application executed from start to finish.
- Console application executed through registration, booking, call-next, and completion.
- 137 test cases/checks/scenarios executed: 137 PASS, 0 FAIL, 0 BLOCKED.
- The application and test suite were executed, not only reviewed.

## Verification of Count

The 137 total is not a duplicate of suite assertions:

- 52 CoreClassesTest assertions
- 10 ValidationTest assertions
- 29 ClinicSystemTest assertions
- 33 labeled live HTTP scenarios from the rerun script
- 1 console end-to-end workflow
- 12 additional live HTTP permission/missing-record scenarios

## Board Logging

Public GitHub verification found zero open issues and zero repository projects. Creating or assigning defects would require authenticated repository authorization, which was not available. Board logging remains a manual action by an authorized maintainer; the defect details are complete in `DEFECT_LOG.md`.

## Final Acceptance Checklist

- [x] Every repository Must requirement identified in the report was tested.
- [x] Test results are supported by fresh Java, HTTP, and console execution.
- [x] All confirmed defects are documented.
- [x] Fixed defects were retested successfully.
- [x] Official lunch-break inconsistency was corrected and retested.
- [x] Remaining board logging was identified as a manual action.
- [x] Testing documentation is complete.

## Remaining Issues

- GitHub Issues/Projects contains no board entries, and confirmed defects were not logged there because repository authorization was unavailable.
- Optional `SaturdayClinicSchedule`, `SundayClinicSchedule`, and `ExtendedHoursClinicSchedule` variants remain explicit alternate configurations, not the default Monday-Friday clinic workflow.

## Post-Fix Integration Retest

The following verification was executed after the integration changes were applied.

### Defect fixes implemented

- DEF-001: removed the UTF-8 BOM from `src/test/ValidationTest.java`.
- DEF-002: added past-date and same-day elapsed-time rejection in `Main.validSlot()` and `ClinicSchedule.isAvailable()`.
- DEF-003: aligned the default `ClinicSchedule` and web appointment options to the 11:00 AM-1:00 PM lunch break and official seven slot starts.

### Compilation and Java tests

| Check | Actual PASS | Actual FAIL |
|---|---:|---:|
| Java compilation of `src/java/*.java` and `src/test/*.java` | Compiled successfully | 0 |
| CoreClassesTest | 52 | 0 |
| ValidationTest | 10 | 0 |
| ClinicSystemTest | 29 | 0 |
| Console workflow | 1 | 0 |

Commands:

```text
javac -encoding UTF-8 -d out src/java/*.java src/test/*.java
java -cp out CoreClassesTest
java -cp out ValidationTest
java -cp out ClinicSystemTest
@('1','2','3','4','5') | java -cp out ClinicConsole
```

### Live HTTP retest

The application was started on port `18080` with an isolated test data file. Fresh HTTP checks returned:

| Scenario | HTTP result |
|---|---:|
| Homepage | 200 |
| Patient signup | 200 |
| Patient profile registration | 200 |
| Past weekday | 400 |
| Same-day past time | 400 |
| Saturday | 400 |
| Sunday | 400 |
| 11:00 AM lunch slot | 400 |
| 12:00 PM lunch slot | 400 |
| 17:00 outside hours | 400 |
| 08:30 off-grid time | 400 |
| 08:00 valid slot | 200 |
| 09:00 valid slot | 200 |
| 10:00 valid slot | 200 |
| 13:00 valid slot | 200 |
| 14:00 valid slot | 200 |
| 15:00 valid slot | 200 |
| 16:00 valid slot | 200 |

Fresh live HTTP result: **18 PASS, 0 FAIL**.

The console workflow completed registration, staff view, call-next, and completion with `A001 COMPLETED`.
