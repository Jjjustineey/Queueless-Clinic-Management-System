# QueueLess Clinic Management System

**Course:** IT211  
**Section:** BSIT 2-3  
**Group:** 2

## Project Description

The QueueLess Clinic System is a software project designed to improve clinic operations by reducing long waiting lines through scheduled appointments, digital patient registration, and organized queue management. It aims to minimize patient waiting time, prevent overcrowding, and provide a more convenient and efficient clinic experience.

## Team Members

| Member | Role |
|---|---|
| Gicanal, Fatima G. | Project Manager |
| Gimana, Lordilyn G. | UI/UX Designer |
| Pernito, Jastine A. | Frontend Developer |
| Dioquino, Carla Jane R. | Backend Developer |
| Gidoc, Gille Ann G. | Documentation |
| Dedase, Jamaica A. | Quality Assurance |

## Requirements

- Java Development Kit (JDK) compatible with the project's Java source code
- A modern web browser
- PowerShell, Command Prompt, or the VS Code integrated terminal

## Run locally

Open PowerShell in the project folder (the folder containing **README.md**) and compile the Java files:

~~~powershell
New-Item -ItemType Directory -Force out
javac -encoding UTF-8 -cp "lib\sqlite-jdbc-3.46.1.3.jar;lib\slf4j-api-2.0.16.jar;lib\jbcrypt-0.4.jar" -d out src\java\*.java src\test\*.java
~~~

Start the application:

~~~powershell
java -cp "out;lib\sqlite-jdbc-3.46.1.3.jar;lib\slf4j-api-2.0.16.jar;lib\jbcrypt-0.4.jar" Main
~~~

### Choosing an appointment schedule

The default schedule is `ClinicSchedule` (weekdays, 8:00 AM–5:00 PM). Choose another rule at startup without changing application code:

~~~powershell
$appClasspath = "out;lib\sqlite-jdbc-3.46.1.3.jar;lib\slf4j-api-2.0.16.jar;lib\jbcrypt-0.4.jar"
java -Dappointment.slot.policy=ExtendedHoursClinicSchedule -cp $appClasspath Main
java -Dappointment.slot.policy=SaturdayClinicSchedule -cp $appClasspath Main
~~~

To add a schedule, put a no-argument class that implements `AppointmentSlotPolicy` on the classpath, then set `appointment.slot.policy` to its class name.

**Note:** Make sure **Main** is the correct entry-point class containing the **main()** method. If the project uses a separate Java HTTP server, start the appropriate server class instead.

To stop the application, press **Ctrl+C** in the terminal.

### Storage and first-run credentials

SQLite is the authoritative storage backend (`data\clinic.db`). The application also writes credential-free CSV snapshots to `data\csv\patients.csv`, `data\csv\appointments.csv`, and `data\csv\queues.csv`. SQLite is saved first; CSV is a recovery/export format for patient profile, appointment, and queue data only. At startup, CSV rows are imported only when their IDs are absent from SQLite; existing SQLite records always win, and repeated imports do not create duplicates. Appointment and queue rows link by appointment ID, and both link to patients by patient ID. CSV files never contain passwords, password hashes, usernames, sessions, or reset codes. If patient profiles are recovered without their SQLite account records, they remain staff-visible patient records and do not become login accounts.

Missing CSV files are treated as empty and reported. Invalid CSV rows are skipped with a warning; the affected CSV file is preserved and is not overwritten. CSV writes use UTF-8, quoted fields, and a temporary file before replacement. The CSV directory can be changed for testing or deployment with `-Dclinic.csv.directory=<path>`.

If an older JSON store exists at `data\store.json` and the SQLite database is empty, the application imports it into SQLite. After a successful import, the plaintext JSON source file is removed. To select the replaceable JSON repository explicitly, launch with `-Dclinic.storage.backend=json`; `-Ddatabase.path=...` and `-Ddata.path=...` override the default data locations.

On first run, random admin and doctor passwords are generated and printed to the server console. To supply your own passwords, set `CLINIC_ADMIN_PASSWORD` and `CLINIC_DOCTOR_PASSWORD` in the environment before launching; configured values must be at least 12 characters. Do not put credentials in source files or commit them.

Password reset uses a demo notification adapter that writes a clearly labeled code to the server console. It does not send email or SMS.

HTTPS can be enabled with a PKCS12 keystore using `-Dclinic.https.keystore=<path>` and `-Dclinic.https.keystore.password=<secret>`; the password should be supplied through deployment configuration, not committed. HTTPS has not been verified with a production certificate. Without a configured keystore and password, the local server uses loopback-only HTTP.

### Bundled runtime dependencies

The runnable dependencies are included under `lib\`: Xerial SQLite JDBC `3.46.1.3`, SLF4J API `2.0.16`, and jbcrypt `0.4`. Include all three in compile and runtime classpaths as shown above.

## Using the app

Patients can register by providing their required personal information, selecting their patient category, choosing a medical service, and scheduling an appointment or selecting a walk-in visit.

After registration, patients can monitor their queue number, queue position, and estimated waiting time. Clinic staff can also assist patients who do not have access to a personal device by registering them directly into the system.

## Features

- Register and manage patient information.
- Schedule and manage clinic appointments.
- Support walk-in and scheduled patient visits.
- Select medical services, including General Consultation, Pediatrics, Maternal Check Up, Dental Check Up, and Laboratory Services.
- Generate and manage patient queue numbers.
- Monitor queue positions and estimated waiting times.
- Prioritize senior citizens, pregnant patients, and persons with disabilities (PWD).
- Support legal guardians registering or assisting patients.
- Manage doctor schedules and clinic appointments.
- Organize clinic operations through different user roles.
- Validate inputs to prevent invalid records and transactions.

## Prototype notes

- This is an academic project developed for IT211.
- Queue positions and estimated waiting times depend on the current queue and clinic operations.
- Priority patients receive appropriate consideration in queue management.
- Patients without personal devices can request assistance from clinic staff.
- Emergency patients should immediately notify clinic staff instead of relying on the regular online queue.
- Actual deployment would require proper database management, security implementation, and user authentication.

## Project files

- **src/web/app.js**: Browser interactions and frontend functionality
- **src/web/index.html**: Web page and user interface
- **src/web/style.css**: Styling and responsive layouts
- **src/java/Appointment.java**: Appointment information and management
- **src/java/AppointmentStatus.java**: Appointment statuses
- **src/java/ClinicConsole.java**: Console-based clinic operations
- **src/java/ClinicSchedule.java**: Clinic schedules
- **src/java/ClinicStaff.java**: Clinic staff information and operations
- **src/java/ClinicWorkflow.java**: Clinic processes and workflows
- **src/java/CsvDataStorage.java**: Credential-free CSV snapshots and recovery for patient, appointment, and queue records
- **src/java/Doctor.java**: Doctor information and management
- **src/java/Main.java**: Main application entry point
- **src/java/MedicalService.java**: Available medical services
- **src/java/Patient.java**: Patient information and management
- **src/java/PatientRecord.java**: Patient records
- **src/java/QueueEntry.java**: Individual queue entries
- **src/java/QueueStatus.java**: Queue statuses
- **src/java/User.java**: User information and account management
- **src/java/UserRole.java**: System user roles
- **src/test/CsvDataStorageTest.java**: CSV integrity, recovery, and restart tests
- **src/test/ClinicSystemTest.java** and **src/test/ValidationTest.java**: Lightweight Java tests
- **docs/proposal.md**: Project proposal
- **docs/class-ownership.md**: Class ownership and member assignments
- **diagrams/**: UML diagrams and other system diagrams

## UML diagrams

1. [Class Diagram (.drawio)](./diagrams/class-diagram.drawio) | [PNG preview](./diagrams/class-diagram.png)
   - Three pages: Accounts and Patient Hierarchy, Appointment and Queue Management, Scheduling and Supporting Services.
2. [Use-Case Diagram (.drawio)](./diagrams/use-case-diagram.drawio) | [PNG preview](./diagrams/use-case-diagram.png)
   - One page covering implemented visitor, patient, clinic staff, doctor, and administrator functionality.
3. [Sequence Diagram (.drawio)](./diagrams/sequence-diagram.drawio) | [PNG preview](./diagrams/sequence-diagram.png)
   - Five pages: Registration and Login, Appointment Booking, Scheduling and Validation, Queue Management, and Appointment Status Updates.

These diagrams document the final Java implementation. Direct Kaneo linking is unavailable because this repository contains no Kaneo credentials or Kaneo project URL. To link them manually in Kaneo, open the Kaneo project page, choose **Add/Edit Project Link**, and use these GitHub links:

- [GitHub Class Diagram](https://github.com/Jjjustineey/Queueless-Clinic-Management-System/blob/main/diagrams/class-diagram.drawio)
- [GitHub Use-Case Diagram](https://github.com/Jjjustineey/Queueless-Clinic-Management-System/blob/main/diagrams/use-case-diagram.drawio)
- [GitHub Sequence Diagram](https://github.com/Jjjustineey/Queueless-Clinic-Management-System/blob/main/diagrams/sequence-diagram.drawio)

## Folder structure

~~~text
QueueLess Clinic Management System/
|-- diagrams/       UML and system diagrams
|-- docs/            Proposal and class ownership
|-- out/             Compiled Java classes
|-- src/
|   |-- java/         Java classes and clinic operations
|   |-- test/         Java test classes
|   |-- web/          HTML, CSS, and JavaScript files
|-- README.md         Setup and usage guide
~~~
