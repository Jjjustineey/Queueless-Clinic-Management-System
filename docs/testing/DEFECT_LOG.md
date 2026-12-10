# Defect Log

| Defect ID | Description | Root cause | Fix implemented | Class or component modified | Retest result | Final status |
|---|---|---|---|---|---|---|
| DEF-001 | `src/test/ValidationTest.java` contained a UTF-8 BOM that stopped Java compilation with `illegal character: '\ufeff'`. | An encoded BOM byte sequence was preserved at the beginning of the test source. | Removed the leading BOM and preserved normal UTF-8 source encoding. | `src/test/ValidationTest.java` | Fresh compilation succeeded. `ValidationTest` rerun: 10 passed, 0 failed. | Fixed and Verified |
| DEF-002 | Past weekdays and same-day past times could be accepted for appointments. | `Main.validSlot()` delegated only to the policy and `ClinicSchedule.isAvailable()` did not reject elapsed dates or times. | Added past-date and same-day past-time checks in both `Main.validSlot()` and `ClinicSchedule.isAvailable()`, while retaining weekday and configured-slot checks. | `src/java/Main.java`, `src/java/ClinicSchedule.java` | ClinicSystemTest past-date check passed. Live HTTP retests returned 400 for a past weekday and `00:00` on the current date. | Fixed and Verified |
| DEF-003 | The default schedule and UI did not match the official 11:00 AM-1:00 PM lunch break and official slot list. | The default constructor used `12:00-13:00`, and `app.js`/tests did not consistently reflect the official starts. | Updated the default schedule to `11:00-13:00` and starts `08:00,09:00,10:00,13:00,14:00,15:00,16:00`; updated the web time options and schedule tests. | `src/java/ClinicSchedule.java`, `src/web/app.js`, `src/test/ClinicSystemTest.java`, `src/test/CoreClassesTest.java` | ClinicSystemTest rejected 11:00 and 12:00. Live HTTP returned 400 for 11:00 and 12:00 and 200 for all seven valid slots. | Fixed and Verified |

## Summary

- Defects discovered: 3
- Fixed: 3
- Verified: 3
- Open: 0

## Final Integration Verification

Verified on 2026-12-10.

- DEF-001: The first three bytes of `src/test/ValidationTest.java` are `2F 2A 2A`, confirming that the UTF-8 BOM is absent. Java compilation and `ValidationTest` pass.
- DEF-002: Fresh Java and HTTP verification reject past weekdays and same-day elapsed times.
- DEF-003: Fresh Java and HTTP verification enforce Monday-Friday, 8:00 AM-5:00 PM, 11:00 AM-1:00 PM, and the seven configured starts.

| Verification | Actual result |
|---|---|
| Java compilation | PASS |
| CoreClassesTest | 52 passed, 0 failed |
| ValidationTest | 10 passed, 0 failed |
| ClinicSystemTest | 29 passed, 0 failed |
| HTTP defect retests | 18 passed, 0 failed |
| Console workflow | PASS |
| 33-scenario complete HTTP flow | Not rerun in this final verification |
