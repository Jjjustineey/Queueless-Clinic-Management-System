# Queueless Clinic Management System

A Java-backed clinic application for patient registration, appointments, and queue management. The built-in HTTP server provides a browser-based patient and staff portal.

**Course:** IT211 – Object-Oriented Programming · **Section:** BSIT 2-3 · **Group:** 2

## Group members and contributions

Class attribution is based on Git history of source changes. Repeated class names indicate shared contributions. The class ownership document describes assignments as proposed, so unverified assignments are not credited as completed code. Nested helper types are attributed with their enclosing type.

| Member | Role | Java classes/types contributed |
|---|---|---|
| Gicanal, Fatima G. | Project Manager | `ClinicSchedule`, `Main` (shared); tests: `CoreClassesTest`, `ClinicSystemTest`, `ValidationTest` (shared) |
| Gimana, Lordilyn G. | UI/UX Designer | `Appointment`, `AppointmentSlotPolicy`, `ClinicSchedule`, `ClinicWorkflow`, `Main`, `Patient`, `QueuePriorityPolicy`, `SundayClinicSchedule` (shared where listed by others) |
| Pernito, Jastine A. | Frontend Developer | `ClinicConsole`, `ClinicWorkflow` (shared) |
| Dioquino, Carla Jane R. | Backend Developer | `Appointment`, `AppointmentSlotPolicies`, `AppointmentStatus`, `AuditLogger`, `BackupService`, `BcryptPasswordHasher`, `ClinicConsole`, `ClinicSchedule`, `ClinicStaff`, `ClinicWorkflow`, `CsrfProtection`, `CsvDataStorage`, `DemoNotificationDelivery`, `DirectoryBackupService`, `Doctor`, `DocumentRepository`, `ExtendedHoursClinicSchedule`, `InMemoryResetCodeService`, `InMemorySessionManager`, `JsonAuditLogger`, `JsonDocumentRepository`, `LegalGuardianPatient`, `Main`, `MedicalService`, `NotificationDelivery`, `PasswordHasher`, `Patient`, `PatientFactory`, `PatientRecord`, `Pbkdf2PasswordHasher`, `PregnantPatient`, `PWDPatient`, `QueueEntry`, `QueueStatus`, `QueueWaitingTimeEstimator`, `RegularPatient`, `ResetCodeService`, `SaturdayClinicSchedule`, `SeniorCitizenPatient`, `SessionManager`, `SQLiteDocumentRepository`, `User`, `UserRole`, `WaitingTimeEstimator`; tests: `CoreClassesTest`, `ClinicSystemTest`, `CsvDataStorageTest`, `ShouldRequirementsTest` (shared) |
| Gidoc, Gille Ann G. | Documentation | No Java class contribution could be verified in source history. |
| Dedase, Jamaica A. | Quality Assurance | No production classes; tests: `BusinessRulesTest`, `TestOnlyAppointmentSlotPolicy`, plus contributions to `CoreClassesTest`, `ClinicSystemTest`, and `ValidationTest`. |

Nested types include `Main.Json`/`Main.Json.Parser`, `ClinicWorkflow.AppointmentSlot`, `PatientFactory.PatientDetails`, `InMemoryResetCodeService.Code`, `InMemorySessionManager.Session`, `CsvDataStorage.CsvParseException`/`CsvStorageException`, and `CsvDataStorageTest.ProcessResult`.

## Technologies and requirements

- JDK 17 or newer (`--release 17`); the project uses Java records.
- Git and a modern web browser. Verified on Windows with OpenJDK 25 using the Java 17 release target.
- No build tool or dependency download is required. Runtime libraries are bundled in `lib/`: SQLite JDBC 3.46.1.3, SLF4J API 2.0.16, and jbcrypt 0.4.
- The exact commands below use Windows PowerShell and Windows classpath separators (`;`). On macOS/Linux, use `/` in paths and `:` between classpath entries; those platforms were not tested here.

## Installation and setup

### 1. Install Java

Install a JDK 17 or newer, then verify both the runtime and compiler:

```powershell
java -version
javac -version
```

Both commands should report version 17 or newer.

### 2. Clone the repository

```powershell
git clone https://github.com/Jjjustineey/Queueless-Clinic-Management-System.git
cd Queueless-Clinic-Management-System
```

### 3. Compile

Run from the repository root:

```powershell
New-Item -ItemType Directory -Force out | Out-Null
javac --release 17 -encoding UTF-8 -cp "lib\sqlite-jdbc-3.46.1.3.jar;lib\slf4j-api-2.0.16.jar;lib\jbcrypt-0.4.jar" -d out src\java\*.java
```

### 4. Run

`Main` starts the built-in HTTP server. Run from the repository root:

```powershell
java -cp "out;lib\sqlite-jdbc-3.46.1.3.jar;lib\slf4j-api-2.0.16.jar;lib\jbcrypt-0.4.jar" Main
```

### 5. Access the application

Open **http://localhost:8080/** in a browser. The server binds to this computer only. If port 8080 is occupied, it tries the next 20 ports; use the actual URL printed in the terminal.

## Additional notes

The app creates its SQLite database at `data\clinic.db` and stores CSV recovery snapshots under `data\csv\`. On first startup, it prints generated passwords for `admin@clinic.local` and `doctor@clinic.local`; keep them private. You can set `CLINIC_ADMIN_PASSWORD` and `CLINIC_DOCTOR_PASSWORD` before starting to supply bootstrap passwords instead. Press **Ctrl+C** in the server terminal to stop it.
