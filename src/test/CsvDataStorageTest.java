import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class CsvDataStorageTest {
    private static int passed;
    private static int failed;

    private static void check(String name, boolean condition) {
        if (condition) {
            passed++;
            System.out.println("PASS: " + name);
        } else {
            failed++;
            System.out.println("FAIL: " + name);
        }
    }

    private static Map<String, Object> sampleDocument() {
        Map<String, Object> document = new LinkedHashMap<>();
        Map<String, Object> patient = Main.obj(
                "id", "patient-100",
                "fullName", "Patient, \"A\"\nSecond line",
                "username", "private-login-name",
                "email", "patient@example.test",
                "mobile", "09170000000",
                "password", "private-password-hash",
                "role", "patient",
                "age", 31,
                "sex", "Female",
                "category", "PWD");
        document.put("users", new ArrayList<>(List.of(patient)));

        Map<String, Object> appointment = Main.obj(
                "id", "appointment-100",
                "patientId", "patient-100",
                "patientName", "Patient, \"A\"\nSecond line",
                "category", "PWD",
                "age", 31,
                "sex", "Female",
                "mobile", "09170000000",
                "email", "patient@example.test",
                "service", "Dental, \"Special\"\nservice",
                "date", "2027-01-04",
                "time", "08:00",
                "priority", 1,
                "queue", 4,
                "status", "Waiting",
                "doctor", "Dr. Lee",
                "createdAt", "2026-12-11T10:00:00Z",
                "walkIn", false,
                "estimatedWaitMinutes", 25);
        document.put("appointments", new ArrayList<>(List.of(appointment)));
        document.put("patientRecords", new ArrayList<>());
        return document;
    }

    private static void testFileCreationAndRoundTrip(Path root) throws Exception {
        Path directory = root.resolve("round-trip");
        Map<String, Object> original = sampleDocument();
        new CsvDataStorage(directory).save(original);

        Path patientFile = directory.resolve("patients.csv");
        Path appointmentFile = directory.resolve("appointments.csv");
        Path queueFile = directory.resolve("queues.csv");
        check("Save creates all three UTF-8 CSV files",
                Files.exists(patientFile) && Files.exists(appointmentFile)
                        && Files.exists(queueFile));

        String csv = Files.readString(patientFile, StandardCharsets.UTF_8)
                + Files.readString(appointmentFile, StandardCharsets.UTF_8)
                + Files.readString(queueFile, StandardCharsets.UTF_8);
        check("CSV excludes passwords, hashes, and usernames",
                !csv.contains("private-password-hash")
                        && !csv.contains("private-login-name")
                        && !csv.contains("password"));
        check("CSV quotes commas, quotes, and embedded newlines",
                csv.contains("\"Patient, \"\"A\"\"\nSecond line\"")
                        && csv.contains("\"Dental, \"\"Special\"\"\nservice\""));

        Map<String, Object> restored = new LinkedHashMap<>();
        CsvDataStorage storage = new CsvDataStorage(directory);
        int imported = storage.loadInto(restored);
        Map<String, Object> appointment = Main.map(Main.list(restored.get("appointments")).get(0));
        Map<String, Object> patient = Main.map(Main.list(restored.get("patientRecords")).get(0));
        check("Patient ID and profile values are restored",
                imported == 2 && "patient-100".equals(patient.get("id"))
                        && "Patient, \"A\"\nSecond line".equals(patient.get("fullName")));
        check("Appointment and queue IDs, status, and relationships are restored",
                "appointment-100".equals(appointment.get("id"))
                        && "patient-100".equals(appointment.get("patientId"))
                        && "Dental, \"Special\"\nservice".equals(appointment.get("service"))
                        && Integer.valueOf(4).equals(appointment.get("queue"))
                        && "Waiting".equals(appointment.get("status"))
                        && Integer.valueOf(25).equals(appointment.get("estimatedWaitMinutes")));

        int secondImport = new CsvDataStorage(directory).loadInto(restored);
        check("Loading the same CSV snapshot does not duplicate records",
                secondImport == 0
                        && Main.list(restored.get("appointments")).size() == 1
                        && Main.list(restored.get("patientRecords")).size() == 1);
    }

    private static void testMissingAndEmptyFiles(Path root) throws Exception {
        Map<String, Object> missing = new LinkedHashMap<>();
        int missingCount = new CsvDataStorage(root.resolve("missing")).loadInto(missing);
        check("Missing CSV files initialize empty collections",
                missingCount == 0 && Main.list(missing.get("patientRecords")).isEmpty()
                        && Main.list(missing.get("appointments")).isEmpty());

        Path emptyDirectory = root.resolve("empty");
        Files.createDirectories(emptyDirectory);
        Files.writeString(emptyDirectory.resolve("patients.csv"), "", StandardCharsets.UTF_8);
        Files.writeString(emptyDirectory.resolve("appointments.csv"), "", StandardCharsets.UTF_8);
        Files.writeString(emptyDirectory.resolve("queues.csv"), "", StandardCharsets.UTF_8);
        Map<String, Object> empty = new LinkedHashMap<>();
        check("Empty CSV files are handled as empty record sets",
                new CsvDataStorage(emptyDirectory).loadInto(empty) == 0
                        && Main.list(empty.get("appointments")).isEmpty());
    }

    private static void testDamagedFilePreservesRecoverableData(Path root) throws Exception {
        Path directory = root.resolve("damaged");
        new CsvDataStorage(directory).save(sampleDocument());
        Path patientFile = directory.resolve("patients.csv");
        String validPrefix = Files.readString(patientFile, StandardCharsets.UTF_8);
        String damagedContents = validPrefix + "patient-broken,\"unfinished";
        Files.writeString(patientFile, damagedContents, StandardCharsets.UTF_8);

        Map<String, Object> restored = new LinkedHashMap<>();
        CsvDataStorage storage = new CsvDataStorage(directory);
        int imported = storage.loadInto(restored);
        check("Valid records before a damaged CSV row are recovered",
                imported == 2 && Main.list(restored.get("patientRecords")).size() == 1
                        && Main.list(restored.get("appointments")).size() == 1);

        storage.save(restored);
        check("Damaged CSV file is preserved and not overwritten",
                damagedContents.equals(Files.readString(patientFile, StandardCharsets.UTF_8)));
    }

    private static void testSqliteConflictPreference(Path root) throws Exception {
        Path directory = root.resolve("conflicts");
        new CsvDataStorage(directory).save(sampleDocument());

        Map<String, Object> sqliteDocument = new LinkedHashMap<>();
        Map<String, Object> sqlitePatient = Main.obj(
                "id", "patient-100", "fullName", "SQLite Name",
                "role", "patient", "password", "sqlite-secret-hash");
        sqliteDocument.put("users", new ArrayList<>(List.of(sqlitePatient)));
        Map<String, Object> sqliteAppointment = Main.obj(
                "id", "appointment-100", "patientId", "patient-100",
                "service", "SQLite Service", "queue", 8, "status", "Checking");
        sqliteDocument.put("appointments", new ArrayList<>(List.of(sqliteAppointment)));

        int imported = new CsvDataStorage(directory).loadInto(sqliteDocument);
        Map<String, Object> appointment =
                Main.map(Main.list(sqliteDocument.get("appointments")).get(0));
        check("SQLite records win CSV ID conflicts without duplicates",
                imported == 0 && "SQLite Service".equals(appointment.get("service"))
                        && Integer.valueOf(8).equals(appointment.get("queue"))
                        && Main.list(sqliteDocument.get("appointments")).size() == 1);
        check("CSV conflict merge does not alter SQLite authentication data",
                "sqlite-secret-hash".equals(
                        Main.map(Main.list(sqliteDocument.get("users")).get(0)).get("password")));
    }

    private static void testInvalidQueueFilePreservesRelatedData(Path root) throws Exception {
        Path directory = root.resolve("invalid-queue");
        new CsvDataStorage(directory).save(sampleDocument());
        Path queueFile = directory.resolve("queues.csv");
        Path appointmentFile = directory.resolve("appointments.csv");
        String damagedQueue = Files.readString(queueFile, StandardCharsets.UTF_8)
                .replace(",\"Waiting\",", ",\"INVALID_STATUS\",");
        Files.writeString(queueFile, damagedQueue, StandardCharsets.UTF_8);
        String appointmentContents = Files.readString(appointmentFile, StandardCharsets.UTF_8);

        Map<String, Object> recovered = new LinkedHashMap<>();
        CsvDataStorage storage = new CsvDataStorage(directory);
        storage.loadInto(recovered);
        storage.save(recovered);
        check("Invalid queue status is skipped and both related CSV files are preserved",
                damagedQueue.equals(Files.readString(queueFile, StandardCharsets.UTF_8))
                        && appointmentContents.equals(
                                Files.readString(appointmentFile, StandardCharsets.UTF_8)));
    }

    private static void testSeparateApplicationRuns(Path root) throws Exception {
        Path applicationDirectory = root.resolve("separate-runs");
        ProcessResult write = runChild("write", applicationDirectory);
        ProcessResult read = runChild("read", applicationDirectory);
        ProcessResult recovery = runChild("restore", applicationDirectory);
        check("Data saved by one application process is available after restart",
                write.exitCode == 0 && read.exitCode == 0
                        && read.output.contains("CSV_RESTART_OK"));
        check("CSV restores records into a fresh SQLite database without credentials",
                recovery.exitCode == 0 && recovery.output.contains("CSV_RESTORE_OK"));
        if (write.exitCode != 0 || read.exitCode != 0 || recovery.exitCode != 0) {
            System.out.println("Separate-run test output:\n"
                    + write.output + read.output + recovery.output);
        }
    }

    private static ProcessResult runChild(String mode, Path directory) throws Exception {
        String javaName = System.getProperty("os.name").toLowerCase().contains("win")
                ? "java.exe" : "java";
        Path executable = Paths.get(System.getProperty("java.home"), "bin", javaName);
        Process process = new ProcessBuilder(
                executable.toString(),
                "-cp",
                System.getProperty("java.class.path"),
                CsvDataStorageTest.class.getName(),
                mode,
                directory.toString())
                .redirectErrorStream(true)
                .start();
        String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        return new ProcessResult(process.waitFor(), output);
    }

    private static void runChildMode(String mode, Path directory) throws Exception {
        System.setProperty("clinic.storage.backend", "sqlite");
        String databaseFile = mode.equals("restore") ? "recovery.db" : "clinic.db";
        System.setProperty("database.path", directory.resolve(databaseFile).toString());
        System.setProperty("data.path", directory.resolve("legacy.json").toString());
        System.setProperty("clinic.csv.directory", directory.resolve("csv").toString());
        System.setProperty("clinic.admin.password", "test-admin-password-12");
        System.setProperty("clinic.doctor.password", "test-doctor-password-12");

        Main.load();
        if (mode.equals("write")) {
            Map<String, Object> patient = Main.addUser(
                    "Restart Patient", "restart_patient", "restart@example.test",
                    "09171112222", "never-export-this-password", "patient");
            patient.put("age", 28);
            patient.put("sex", "Female");
            patient.put("category", "Pregnant");
            patient.put("registered", true);

            Main.list(Main.db.get("appointments")).add(Main.obj(
                    "id", "restart-appointment",
                    "patientId", patient.get("id"),
                    "patientName", patient.get("fullName"),
                    "category", "Pregnant",
                    "age", 28,
                    "sex", "Female",
                    "mobile", patient.get("mobile"),
                    "email", patient.get("email"),
                    "service", "General Consultation",
                    "date", "2027-01-04",
                    "time", "08:00",
                    "priority", 1,
                    "queue", 9,
                    "status", "Waiting",
                    "doctor", "Dr. Restart",
                    "createdAt", "2026-12-11T10:00:00Z",
                    "walkIn", false,
                    "estimatedWaitMinutes", 30));
            Main.save();
            return;
        }

        if (mode.equals("restore")) {
            List<Object> patients = Main.list(Main.db.get("patientRecords"));
            Map<String, Object> recoveredAppointment =
                    Main.appointmentById("restart-appointment");
            if (patients.size() != 1 || recoveredAppointment == null
                    || !"restart@example.test".equals(
                            Main.map(patients.get(0)).get("email"))
                    || Main.map(patients.get(0)).containsKey("password")
                    || Main.list(Main.db.get("users")).stream()
                            .anyMatch(value -> "patient".equals(
                                    Main.map(value).get("role")))) {
                throw new AssertionError("CSV recovery changed authentication or lost patient data.");
            }
            System.out.println("CSV_RESTORE_OK");
            return;
        }

        if (!mode.equals("read")) throw new IllegalArgumentException("Unknown child mode.");
        Map<String, Object> patient = Main.findUser("unused");
        for (Object value : Main.list(Main.db.get("users"))) {
            Map<String, Object> current = Main.map(value);
            if ("restart@example.test".equals(current.get("email"))) patient = current;
        }
        Map<String, Object> appointment = Main.appointmentById("restart-appointment");
        if (patient == null || appointment == null
                || Main.list(Main.db.get("appointments")).size() != 1
                || !Main.verifyPassword(patient, "never-export-this-password")) {
            throw new AssertionError("SQLite records did not survive process restart.");
        }

        String csv = Files.readString(directory.resolve("csv").resolve("patients.csv"),
                StandardCharsets.UTF_8)
                + Files.readString(directory.resolve("csv").resolve("appointments.csv"),
                        StandardCharsets.UTF_8)
                + Files.readString(directory.resolve("csv").resolve("queues.csv"),
                        StandardCharsets.UTF_8);
        if (csv.contains("never-export-this-password")
                || csv.toLowerCase().contains("password")) {
            throw new AssertionError("CSV contains authentication data.");
        }
        System.out.println("CSV_RESTART_OK");
    }

    public static void main(String[] args) throws Exception {
        if (args.length == 2 && (args[0].equals("write")
                || args[0].equals("read") || args[0].equals("restore"))) {
            runChildMode(args[0], Paths.get(args[1]));
            return;
        }

        Path root = Files.createTempDirectory("queueless-csv-test");
        testFileCreationAndRoundTrip(root);
        testMissingAndEmptyFiles(root);
        testDamagedFilePreservesRecoverableData(root);
        testSqliteConflictPreference(root);
        testInvalidQueueFilePreservesRelatedData(root);
        testSeparateApplicationRuns(root);

        System.out.println("\nCSV data storage tests: " + passed + " passed, "
                + failed + " failed.");
        if (failed > 0) System.exit(1);
    }

    private static final class ProcessResult {
        private final int exitCode;
        private final String output;

        private ProcessResult(int exitCode, String output) {
            this.exitCode = exitCode;
            this.output = output;
        }
    }
}
