# QueueLess Clinic Management System

QueueLess is a web-based patient registration, appointment booking, and queue management system for the Rural Health Unit of Bulan. It helps patients and clinic staff organize visits and monitor queues.

## Team Members and Contributions

| Member | Role | Classes and code contributions |
|---|---|---|
| Fatima Gicanal | Project Manager | Assigned `ClinicWorkflow`, `User`, and `UserRole`; fixed integration defects and supported validation, dry-runs, demo planning, and rehearsal. Also updated `ClinicSchedule`, `Main`, browser integration, and tests. |
| Lordilyn Gimena | Lead Developer | `ClinicConsole`, `MedicalService`, and `ClinicSchedule`; led type/polymorphism design, policy extension, integration of member classes, and final compile/run check. Also contributed `AppointmentSlotPolicy`, `QueuePriorityPolicy`, and `SundayClinicSchedule`. |
| Jastine Pernito | Frontend Developer | GitHub: `Jjjustineey`; Gmail: `pernitojastine07@gmail.com`. Assigned `Patient` and `PatientRecord`; built the main flow and staff view and contributed the browser UI and Swing result presentation. |
| Carla Jane Dioquino | Backend Developer | Assigned `Main`, `Appointment`, and `AppointmentStatus`; implemented model validation, patient types/factory, appointment policies, queue capacity, exceptions, and backend storage, security, sessions, audit, backup, notification, and wait-time services. Key classes: `PatientFactory`, `AppointmentSlotPolicies`, `WeeklyClinicSchedule`, `SQLiteDocumentRepository`, `CsvDataStorage`. |
| Gille Ann Gidoc | Documentation | Assigned `ClinicStaff` and `Doctor`; maintained documentation and validation rules, updated class/sequence diagrams, completed UML diagrams, and prepared this README. |
| Jamaica Dedase | QA / Tester | GitHub: `dedasejamaica5-crypto`; Gmail: `dedasejamaica5@gmail.com`. Assigned `QueueEntry` and `QueueStatus`; tested invalid inputs, patient types, policies, and the full flow and recorded results/defects. Test classes: `BusinessRulesTest`, `ClinicSystemTest`, `CoreClassesTest`, `TestOnlyAppointmentSlotPolicy`, `ValidationTest`, `CsvDataStorageTest`, `ScheduleIntegrationTest`, `ShouldRequirementsTest`. |

Assignments reflect the task list, ownership record, repository history, and implemented source. Feature contributors also added focused tests. The Swing GUI is implemented for Task 6.08 and uses the shared `ClinicWorkflow` application class.

## Technologies

- Java (JDK 11 or later) and the built-in Java HTTP server
- HTML, CSS, and JavaScript
- SQLite through JDBC; bundled SQLite JDBC, SLF4J, and jbcrypt libraries in `lib\`
- CSV files for patient, appointment, and queue data exports

## Run on Windows

1. Install a JDK (version 11 or later) and Visual Studio Code.
2. In VS Code, choose **File > Open Folder...** and select the project root (the folder containing this README). Choose **Terminal > New Terminal**; commands below assume the terminal is at the project root.
3. Check that both the Java runtime and compiler are available:

   ```powershell
   java -version
   javac -version
   ```

4. Compile the application. The required JAR libraries are already included in `lib\`:

   ```powershell
   New-Item -ItemType Directory -Force out
   javac -encoding UTF-8 -cp "lib\*" -d out src\java\*.java
   ```

5. Start the server:

   ```powershell
   java -cp "out;lib\*" Main
   ```

6. Open **http://localhost:8080** in a browser. If that port is busy, the application tries the next available ports and prints the actual website URL in the terminal.
7. Stop the server with **Ctrl+C** in that terminal.

## Swing GUI

Compile the application and Swing GUI:

```powershell
New-Item -ItemType Directory -Force out
javac -encoding UTF-8 -cp "lib\*" -d out src\java\*.java
```

Start the Swing interface:

```powershell
java -cp "out;lib\*" ClinicSwing
```

The Swing interface uses the existing `ClinicWorkflow` application class. The original console interface remains available:

```powershell
java -cp "out;lib\*" ClinicConsole
```

## Database and Storage

By default, the SQLite database is created at `data\clinic.db`, relative to the project root. CSV data exports are stored in `data\csv\`. Keep the terminal working directory at the project root so the application can find its web files and storage folders.
