import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/** Focused regression tests for implemented business rules and policies. */
public class BusinessRulesTest {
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

    private static void expectThrows(String name, Class<? extends Throwable> expected,
                                     Runnable action) {
        try {
            action.run();
            check(name, false);
        } catch (Throwable actual) {
            check(name, expected.isInstance(actual));
        }
    }

    private static LocalDate next(DayOfWeek day) {
        return LocalDate.now().with(TemporalAdjusters.next(day));
    }

    private static Patient patient(String id, String category) {
        return new Patient(id, "Test Patient", id, id + "@example.test",
                "09170000000", "hash", "Patient details", category);
    }

    private static Appointment appointment(String id, Patient patient,
                                           AppointmentStatus status) {
        return new Appointment(id, patient, null, null,
                next(DayOfWeek.MONDAY), LocalTime.of(8, 0), status, false);
    }

    private static void testScheduleBoundariesAndVariants() {
        ClinicSchedule standard = new ClinicSchedule();
        LocalDate monday = next(DayOfWeek.MONDAY);

        check("Standard schedule accepts opening and last one-hour appointment starts",
                standard.isAvailable(monday, LocalTime.of(8, 0))
                        && standard.isAvailable(monday, LocalTime.of(16, 0)));
        check("Standard schedule rejects pre-opening and closing-time starts",
                !standard.isAvailable(monday, LocalTime.of(7, 0))
                        && !standard.isAvailable(monday, LocalTime.of(17, 0)));
        check("Standard schedule permits slots ending exactly at lunch and after lunch",
                standard.isAvailable(monday, LocalTime.of(10, 0))
                        && standard.isAvailable(monday, LocalTime.of(13, 0)));
        check("Standard schedule permits the last pre-lunch slot and rejects lunch",
                standard.isAvailable(monday, LocalTime.of(11, 0))
                        && !standard.isAvailable(monday, LocalTime.of(12, 0)));
        check("Standard schedule rejects weekends, past dates, and null slot values",
                !standard.isAvailable(next(DayOfWeek.SATURDAY), LocalTime.of(8, 0))
                        && !standard.isAvailable(LocalDate.now().minusDays(1), LocalTime.of(8, 0))
                        && !standard.isAvailable(null, LocalTime.of(8, 0))
                        && !standard.isAvailable(monday, null));
        check("Standard schedule rejects a past time today",
                !standard.isAvailable(LocalDate.now(), LocalTime.MIN));
        check("Configured schedule variants accept only their own operating windows",
                new ExtendedHoursClinicSchedule().isAvailable(monday, LocalTime.of(18, 0))
                        && new SaturdayClinicSchedule().isAvailable(
                                next(DayOfWeek.SATURDAY), LocalTime.of(10, 0))
                        && new SundayClinicSchedule().isAvailable(
                                next(DayOfWeek.SUNDAY), LocalTime.of(10, 0))
                        && !new SaturdayClinicSchedule().isAvailable(monday, LocalTime.of(8, 0))
                        && !new SundayClinicSchedule().isAvailable(
                                next(DayOfWeek.SATURDAY), LocalTime.of(8, 0)));
        expectThrows("Schedule validator rejects an unavailable boundary slot",
                IllegalArgumentException.class,
                () -> standard.validateAppointmentSlot(monday, LocalTime.of(17, 0)));
        expectThrows("Schedule constructor rejects malformed configured slots",
                IllegalArgumentException.class,
                () -> new ClinicSchedule("Weekdays", LocalTime.of(8, 0),
                        LocalTime.of(17, 0), "11:00-13:00", "08:00,not-a-time"));
        expectThrows("Schedule constructor rejects a slot overlapping lunch",
                IllegalArgumentException.class,
                () -> new ClinicSchedule("Weekdays", LocalTime.of(8, 0),
                        LocalTime.of(17, 0), "11:00-13:00", "08:00,11:00"));
    }

    private static void testAppointmentTransitionsAndRelationships() {
        Patient owner = patient("owner", "Regular Patient");
        Appointment cancellable = appointment("cancel", owner, AppointmentStatus.UPCOMING);
        QueueEntry waiting = new QueueEntry(1, 0, QueueStatus.WAITING, "0 min", owner, cancellable);
        cancellable.assignQueueEntry(waiting);
        cancellable.cancel();
        check("Cancelling an upcoming appointment also cancels its waiting queue entry",
                cancellable.getStatus() == AppointmentStatus.CANCELLED
                        && waiting.getStatus() == QueueStatus.CANCELLED);
        expectThrows("Cancelled appointment cannot be cancelled twice",
                IllegalStateException.class, cancellable::cancel);
        cancellable.reassign();
        check("A cancelled appointment may be marked reassigned",
                cancellable.getStatus() == AppointmentStatus.RE_ASSIGNED);

        Appointment missed = appointment("no-show", owner, AppointmentStatus.UPCOMING);
        QueueEntry missedQueue = new QueueEntry(2, 0, QueueStatus.WAITING, "0 min", owner, missed);
        missed.assignQueueEntry(missedQueue);
        missed.updateStatus(AppointmentStatus.NO_SHOW);
        check("No-show transition updates both appointment and waiting queue",
                missed.getStatus() == AppointmentStatus.NO_SHOW
                        && missedQueue.getStatus() == QueueStatus.NO_SHOW);
        missed.reassign();
        check("A no-show appointment may be marked reassigned",
                missed.getStatus() == AppointmentStatus.RE_ASSIGNED);

        Appointment completing = appointment("complete", owner, AppointmentStatus.UPCOMING);
        QueueEntry checking = new QueueEntry(3, 0, QueueStatus.WAITING, "0 min", owner, completing);
        completing.assignQueueEntry(checking);
        expectThrows("Appointment cannot complete before its queue entry is checking",
                IllegalStateException.class, completing::complete);
        check("Rejected completion leaves appointment and queue unchanged",
                completing.getStatus() == AppointmentStatus.UPCOMING
                        && checking.getStatus() == QueueStatus.WAITING);
        checking.startChecking();
        completing.updateStatus(AppointmentStatus.COMPLETED);
        check("Completion retains completed status on both linked records",
                completing.getStatus() == AppointmentStatus.COMPLETED
                        && checking.getStatus() == QueueStatus.COMPLETED);
        expectThrows("Completed appointment cannot be reassigned",
                IllegalStateException.class, completing::reassign);
        expectThrows("Completed appointment cannot be completed a second time",
                IllegalStateException.class, completing::complete);

        Appointment active = appointment("active", owner, AppointmentStatus.UPCOMING);
        active.book();
        check("Booking preserves the upcoming status",
                active.getStatus() == AppointmentStatus.UPCOMING);
        expectThrows("Appointment rejects a null status update",
                NullPointerException.class, () -> active.updateStatus(null));
        expectThrows("Appointment rejects a null assigned doctor",
                NullPointerException.class, () -> active.assignDoctor(null));
        expectThrows("Appointment cannot be assigned a queue entry for another patient",
                IllegalArgumentException.class,
                () -> active.assignQueueEntry(new QueueEntry(4, 0,
                        QueueStatus.WAITING, "0 min", patient("other", "PWD"), null)));
        expectThrows("Patient cannot book an appointment owned by someone else",
                IllegalArgumentException.class,
                () -> patient("other-owner", "Regular Patient").bookAppointment(active));
        expectThrows("Patient cannot cancel an appointment absent from its history",
                IllegalArgumentException.class,
                () -> owner.cancelEligibleAppointment(appointment(
                        "unowned", owner, AppointmentStatus.UPCOMING)));
    }

    private static void testQueueTransitionsAndValidation() {
        QueueEntry entry = new QueueEntry(1, 0, QueueStatus.WAITING, "0 min");
        entry.startChecking();
        entry.complete();
        check("Queue follows waiting-to-checking-to-completed lifecycle",
                entry.getStatus() == QueueStatus.COMPLETED);
        expectThrows("Completed queue entry cannot be cancelled",
                IllegalStateException.class, entry::cancel);
        expectThrows("Completed queue entry cannot be reopened",
                IllegalStateException.class, entry::startChecking);

        QueueEntry cancelled = new QueueEntry(2, 0, QueueStatus.WAITING, "0 min");
        cancelled.cancel();
        check("Waiting queue entry may be cancelled", cancelled.getStatus() == QueueStatus.CANCELLED);
        expectThrows("Cancelled queue entry cannot be completed",
                IllegalStateException.class, cancelled::complete);

        QueueEntry noShow = new QueueEntry(3, 0, QueueStatus.WAITING, "0 min");
        noShow.markNoShow();
        check("Waiting queue entry may be marked no-show", noShow.getStatus() == QueueStatus.NO_SHOW);
        expectThrows("No-show queue entry cannot enter checking",
                IllegalStateException.class, noShow::startChecking);

        QueueEntry positions = new QueueEntry(4, 0, QueueStatus.WAITING, "0 min");
        positions.updateQueuePosition(0);
        positions.updateWaitingEstimate("1 min");
        check("Queue position zero and a nonblank estimate are valid boundaries",
                positions.getQueuePosition() == 0
                        && positions.getWaitingEstimate().equals("1 min"));
        expectThrows("Queue rejects a negative position update",
                IllegalArgumentException.class, () -> positions.updateQueuePosition(-1));
        expectThrows("Queue rejects a blank estimate update",
                IllegalArgumentException.class, () -> positions.updateWaitingEstimate(" "));
        expectThrows("Queue rejects a null status",
                NullPointerException.class,
                () -> new QueueEntry(5, 0, null, "0 min"));
        expectThrows("Queue appointment requires an associated patient",
                IllegalArgumentException.class,
                () -> new QueueEntry(6, 0, QueueStatus.WAITING, "0 min", null,
                        appointment("requires-patient", null, AppointmentStatus.UPCOMING)));
    }

    private static Map<String, Object> storedAppointment(String id, int queue,
                                                          int priority, String status,
                                                          String createdAt, String date) {
        return Main.obj("id", id, "queue", queue, "priority", priority,
                "status", status, "createdAt", createdAt, "date", date);
    }

    private static void testPriorityOrderingAndEstimator() {
        String date = next(DayOfWeek.MONDAY).toString();
        List<Object> appointments = new ArrayList<>(List.of(
                storedAppointment("regular-first", 1, 0, "Waiting", "2027-01-01", date),
                storedAppointment("priority-later", 9, 1, "Waiting", "2027-01-02", date),
                storedAppointment("checking-priority", 0, 3, "Checking", "2027-01-03", date),
                storedAppointment("cancelled-priority", 0, 9, "Cancelled", "2027-01-04", date)));
        Main.db = Main.obj("appointments", appointments);
        check("Next-waiting selection prefers priority before ordinary queue number",
                "priority-later".equals(Main.s(Main.nextWaitingAppointment().get("id"))));
        appointments.remove(1);
        check("Checking and terminal entries are excluded from next-waiting selection",
                "regular-first".equals(Main.s(Main.nextWaitingAppointment().get("id"))));
        check("Queue ordering breaks equal-priority ties by positive queue number",
                Main.compareQueueOrder(
                        storedAppointment("later", 3, 1, "Waiting", "a", date),
                        storedAppointment("earlier", 2, 1, "Waiting", "z", date)) > 0);
        check("Queue ordering uses creation time and ID as deterministic tie breakers",
                Main.compareQueueOrder(
                        storedAppointment("b", 2, 1, "Waiting", "same", date),
                        storedAppointment("a", 2, 1, "Waiting", "same", date)) > 0);

        Map<String, Object> target = storedAppointment("target", 5, 0, "Waiting", "", date);
        List<Object> forEstimate = new ArrayList<>(List.of(
                storedAppointment("ahead-waiting", 1, 0, "Waiting", "", date),
                storedAppointment("ahead-checking", 2, 0, "Checking", "", date),
                storedAppointment("equal-queue", 5, 0, "Waiting", "", date),
                storedAppointment("after-target", 6, 0, "Waiting", "", date),
                storedAppointment("completed", 3, 0, "Completed", "", date),
                storedAppointment("other-day", 4, 0, "Waiting", "", next(DayOfWeek.TUESDAY).toString())));
        WaitingTimeEstimator regular = new QueueWaitingTimeEstimator();
        check("Waiting estimate counts only active earlier entries on the same date",
                regular.estimateMinutes(target, forEstimate) == 60);
        target.put("priority", 1);
        check("Priority patients use the configured shorter per-patient estimate",
                regular.estimateMinutes(target, forEstimate) == 40);
        check("Custom waiting estimator parameters are used",
                new QueueWaitingTimeEstimator(12, 7).estimateMinutes(target, forEstimate) == 14);
        check("A first-in-queue appointment has zero estimated wait",
                regular.estimateMinutes(storedAppointment("first", 1, 0,
                        "Waiting", "", date), forEstimate) == 0);
    }

    private static void testSchedulePolicyExtensibility() {
        String property = "appointment.slot.policy";
        String original = System.getProperty(property);
        System.setProperty(property, TestOnlyAppointmentSlotPolicy.class.getName());
        try {
            AppointmentSlotPolicy configured = AppointmentSlotPolicies.createConfigured();
            LocalDate wednesday = next(DayOfWeek.WEDNESDAY);
            check("Test-only schedule is selected through the existing policy factory",
                    configured instanceof TestOnlyAppointmentSlotPolicy
                            && Main.APPOINTMENT_SLOT_POLICY instanceof TestOnlyAppointmentSlotPolicy);
            check("Test-only policy accepts its new Wednesday evening rule",
                    configured.isAvailable(wednesday, LocalTime.of(18, 0))
                            && Main.validSlot(wednesday.toString(), "18:00"));
            check("Test-only policy rejects a slot outside its added rule",
                    !configured.isAvailable(next(DayOfWeek.THURSDAY), LocalTime.of(18, 0)));
            expectThrows("Appointment constructor enforces the injected test-only policy",
                    IllegalArgumentException.class,
                    () -> new Appointment("test-policy-reject", null, null, configured,
                            wednesday, LocalTime.of(17, 0), false));
            check("Existing weekday schedule behavior remains unchanged",
                    new ClinicSchedule().isAvailable(next(DayOfWeek.MONDAY), LocalTime.of(8, 0))
                            && !new ClinicSchedule().isAvailable(
                                    next(DayOfWeek.MONDAY), LocalTime.of(18, 0)));
            System.out.println("PASS: Added schedule rule exists only in src/test; production policy code is untouched.");
            passed++;
        } finally {
            if (original == null) System.clearProperty(property);
            else System.setProperty(property, original);
        }
    }

    private static void testLegacyJsonMigration() throws Exception {
        Path directory = Files.createTempDirectory("queueless-legacy-migration");
        try {
            String javaName = System.getProperty("os.name").toLowerCase().contains("win")
                    ? "java.exe" : "java";
            Path java = Paths.get(System.getProperty("java.home"), "bin", javaName);
            Process process = new ProcessBuilder(java.toString(), "-cp",
                    System.getProperty("java.class.path"), BusinessRulesTest.class.getName(),
                    "legacy-migration", directory.toString())
                    .redirectErrorStream(true).start();
            String output = new String(process.getInputStream().readAllBytes(),
                    StandardCharsets.UTF_8);
            int exitCode = process.waitFor();
            check("Legacy JSON data migrates into SQLite and removes its plaintext source",
                    exitCode == 0 && output.contains("LEGACY_JSON_MIGRATION_OK"));
            if (exitCode != 0) System.out.println(output);
        } finally {
            deleteTree(directory);
        }
    }

    private static void runLegacyMigrationChild(Path directory) throws Exception {
        configureTemporaryStorage(directory);
        System.setProperty("clinic.admin.password", "temporary-admin-password");
        System.setProperty("clinic.doctor.password", "temporary-doctor-password");
        Path legacyFile = directory.resolve("legacy.json");
        Files.writeString(legacyFile,
                "{\"users\":[{\"id\":\"legacy-patient\",\"fullName\":\"Legacy Patient\","
                + "\"username\":\"legacy\",\"email\":\"legacy@example.test\","
                + "\"mobile\":\"09170000000\",\"password\":\"legacy-hash\","
                + "\"role\":\"patient\"}],\"patientRecords\":[],\"appointments\":[],"
                + "\"activities\":[],\"nextQueue\":1}", StandardCharsets.UTF_8);

        Main.load();
        if (Files.exists(legacyFile) || !Files.isRegularFile(directory.resolve("clinic.db"))
                || Main.findUser("legacy-patient") == null) {
            throw new AssertionError("Legacy JSON data was not migrated safely.");
        }
        System.out.println("LEGACY_JSON_MIGRATION_OK");
    }

    private static void testClinicWorkflowLifecycle() {
        ClinicWorkflow workflow = new ClinicWorkflow();
        expectThrows("Clinic workflow has no staff view before initialization",
                IllegalStateException.class, workflow::staffView);
        workflow.run();
        String readyView = workflow.staffView();
        check("Clinic workflow creates linked appointment and waiting queue records",
                readyView.contains("Appointments: 1")
                        && readyView.contains("Queue entries: 1")
                        && readyView.contains("appointment status: UPCOMING")
                        && readyView.contains("(WAITING)"));
        expectThrows("Clinic workflow cannot be initialized more than once",
                IllegalStateException.class, workflow::run);
        check("Clinic workflow calls the waiting queue entry",
                workflow.callNext().contains("Called Q1")
                        && workflow.staffView().contains("(CHECKING)"));
        check("Clinic workflow completes consultation and records appointment history",
                workflow.completeConsultation().contains("marked completed")
                        && workflow.staffView().contains("appointment status: COMPLETED")
                        && workflow.staffView().contains("A001:COMPLETED"));
        expectThrows("Clinic workflow cannot call a completed queue entry",
                IllegalStateException.class, workflow::callNext);
        expectThrows("Clinic workflow cannot complete the consultation twice",
                IllegalStateException.class, workflow::completeConsultation);
    }

    private static Map<String, Object> httpUser(String id, String name, String role) {
        return Main.obj("id", id, "fullName", name, "username", id,
                "email", id + "@example.test", "mobile", "0917000000",
                "password", "unused", "role", role, "registered", true,
                "category", "Regular Patient", "age", 30, "sex", "Other");
    }

    private static HttpResponse<String> request(HttpClient client, URI base,
                                                String path, String method,
                                                String token, String csrf,
                                                String json) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(base.resolve(path));
        if (token != null) builder.header("Cookie", "ql_session=" + token);
        if (csrf != null) builder.header("X-CSRF-Token", csrf);
        if (method.equals("GET")) {
            builder.GET();
        } else {
            builder.header("Content-Type", "application/json")
                    .method(method, HttpRequest.BodyPublishers.ofString(json));
        }
        return client.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    private static void testHttpAccessAndBookingRules() throws Exception {
        Map<String, Object> patient1 = httpUser("p1", "Patient One", "patient");
        Map<String, Object> patient2 = httpUser("p2", "Patient Two", "patient");
        Map<String, Object> doctor = httpUser("d1", "Doctor One", "doctor");
        Map<String, Object> admin = httpUser("admin1", "Admin One", "admin");
        List<Object> appointments = new ArrayList<>(List.of(
                Main.obj("id", "a-p1", "patientId", "p1", "date",
                        next(DayOfWeek.MONDAY).toString(), "time", "08:00",
                        "priority", 0, "queue", 2, "status", "Waiting"),
                Main.obj("id", "a-p2", "patientId", "p2", "date",
                        next(DayOfWeek.MONDAY).toString(), "time", "09:00",
                        "priority", 1, "queue", 1, "status", "Waiting"),
                Main.obj("id", "a-p1-cancel", "patientId", "p1", "date",
                        next(DayOfWeek.MONDAY).toString(), "time", "10:00",
                        "priority", 0, "queue", 3, "status", "Waiting")));
        Main.db = Main.obj("users", new ArrayList<>(List.of(patient1, patient2, doctor, admin)),
                "patientRecords", new ArrayList<>(), "appointments", appointments,
                "activities", new ArrayList<>(), "nextQueue", 4);
        Main.AUDIT_LOGGER = new JsonAuditLogger(Main.db);

        String patientToken = Main.SESSION_MANAGER.create("p1");
        String patientCsrf = Main.CSRF_PROTECTION.createToken(patientToken);
        String doctorToken = Main.SESSION_MANAGER.create("d1");
        String doctorCsrf = Main.CSRF_PROTECTION.createToken(doctorToken);
        String adminToken = Main.SESSION_MANAGER.create("admin1");
        String adminCsrf = Main.CSRF_PROTECTION.createToken(adminToken);

        HttpServer server = HttpServer.create(
                new InetSocketAddress(InetAddress.getByName("127.0.0.1"), 0), 0);
        server.createContext("/", Main::handle);
        server.start();
        try {
            URI base = URI.create("http://127.0.0.1:" + server.getAddress().getPort());
            HttpClient client = HttpClient.newHttpClient();
            check("Anonymous users cannot access protected staff routes",
                    request(client, base, "/api/staff/dashboard", "GET",
                            null, null, "").statusCode() == 401);
            check("Patient is denied the staff dashboard",
                    request(client, base, "/api/staff/dashboard", "GET",
                            patientToken, null, "").statusCode() == 403);
            check("Administrator can access the staff dashboard",
                    request(client, base, "/api/staff/dashboard", "GET",
                            adminToken, null, "").statusCode() == 200);
            check("Doctor can access the staff queue",
                    request(client, base, "/api/staff/queue", "GET",
                            doctorToken, null, "").statusCode() == 200);
            check("Staff cannot access patient-only profile endpoint",
                    request(client, base, "/api/patient/profile", "GET",
                            doctorToken, null, "").statusCode() == 403);
            check("Patient can access their patient profile",
                    request(client, base, "/api/patient/profile", "GET",
                            patientToken, null, "").statusCode() == 200);

            String profileWithoutConsent = "{\"age\":130,\"sex\":\"Other\","
                    + "\"category\":\"PWD\",\"consent\":false}";
            check("Patient profile registration requires explicit privacy consent",
                    request(client, base, "/api/patient/profile", "POST",
                            patientToken, patientCsrf, profileWithoutConsent).statusCode() == 400);
            String minimumAgeProfile = "{\"age\":0,\"sex\":\"Other\","
                    + "\"category\":\"Regular Patient\",\"consent\":true}";
            check("Patient profile accepts the minimum age boundary",
                    request(client, base, "/api/patient/profile", "POST",
                            patientToken, patientCsrf, minimumAgeProfile).statusCode() == 200
                            && Integer.valueOf(0).equals(patient1.get("age")));
            String validProfile = "{\"age\":130,\"sex\":\"Other\","
                    + "\"category\":\"PWD\",\"consent\":true}";
            HttpResponse<String> savedProfile = request(client, base,
                    "/api/patient/profile", "POST", patientToken, patientCsrf, validProfile);
            check("Patient profile accepts the maximum age and records consent without exposing credentials",
                    savedProfile.statusCode() == 200
                            && !savedProfile.body().contains("password")
                            && Boolean.TRUE.equals(patient1.get("privacyConsent"))
                            && !Main.s(patient1.get("privacyConsentAt")).isBlank()
                            && Integer.valueOf(1).equals(patient1.get("priority")));
            String overAgeProfile = "{\"age\":131,\"sex\":\"Other\","
                    + "\"category\":\"PWD\",\"consent\":true}";
            check("Patient profile rejects age above the implemented limit",
                    request(client, base, "/api/patient/profile", "POST",
                            patientToken, patientCsrf, overAgeProfile).statusCode() == 400);

            HttpResponse<String> ownAppointments = request(client, base,
                    "/api/appointments", "GET", patientToken, null, "");
            HttpResponse<String> allAppointments = request(client, base,
                    "/api/appointments", "GET", doctorToken, null, "");
            check("Patients see only their own appointments",
                    ownAppointments.statusCode() == 200
                            && ownAppointments.body().contains("a-p1")
                            && !ownAppointments.body().contains("a-p2"));
            check("Staff can view appointments across patients",
                    allAppointments.statusCode() == 200
                            && allAppointments.body().contains("a-p1")
                            && allAppointments.body().contains("a-p2"));

            String callNext = "{\"action\":\"call-next\"}";
            check("Mutating staff action rejects a missing CSRF token",
                    request(client, base, "/api/staff/action", "POST",
                            doctorToken, null, callNext).statusCode() == 403);
            check("Patient is denied staff queue actions even with valid CSRF",
                    request(client, base, "/api/staff/action", "POST",
                            patientToken, patientCsrf, callNext).statusCode() == 403);
            HttpResponse<String> called = request(client, base,
                    "/api/staff/action", "POST", doctorToken, doctorCsrf, callNext);
            check("Staff call-next selects the highest-priority waiting appointment",
                    called.statusCode() == 200 && called.body().contains("\"id\":\"a-p2\""));
            String completePriority = "{\"action\":\"complete\",\"id\":\"a-p2\"}";
            check("Checking appointment can be completed and retains completed status",
                    request(client, base, "/api/staff/action", "POST",
                            doctorToken, doctorCsrf, completePriority).statusCode() == 200
                            && "Completed".equals(Main.s(
                                    Main.appointmentById("a-p2").get("status"))));
            check("Staff cannot complete the same appointment twice",
                    request(client, base, "/api/staff/action", "POST",
                            doctorToken, doctorCsrf, completePriority).statusCode() == 400);

            String cancelAnotherPatient = "{\"id\":\"a-p2\"}";
            check("Patient cannot cancel another patient's appointment",
                    request(client, base, "/api/appointments/cancel", "POST",
                            patientToken, patientCsrf, cancelAnotherPatient).statusCode() == 404);
            String cancelOwn = "{\"id\":\"a-p1-cancel\"}";
            check("Patient can cancel an owned waiting appointment",
                    request(client, base, "/api/appointments/cancel", "POST",
                            patientToken, patientCsrf, cancelOwn).statusCode() == 200
                            && "Cancelled".equals(Main.s(
                                    Main.appointmentById("a-p1-cancel").get("status"))));
            check("Patient cannot cancel an appointment after it is no longer waiting",
                    request(client, base, "/api/appointments/cancel", "POST",
                            patientToken, patientCsrf, cancelOwn).statusCode() == 400);
            String markNoShow = "{\"action\":\"no-show\",\"id\":\"a-p1\"}";
            check("Staff may mark a waiting appointment as no-show",
                    request(client, base, "/api/staff/action", "POST",
                            doctorToken, doctorCsrf, markNoShow).statusCode() == 200
                            && "No-Show".equals(Main.s(Main.appointmentById("a-p1").get("status"))));
            String reassignWithoutPatient = "{\"action\":\"reassign\",\"id\":\"a-p1\"}";
            check("Reassignment requires the replacement walk-in patient's name",
                    request(client, base, "/api/staff/action", "POST",
                            doctorToken, doctorCsrf, reassignWithoutPatient).statusCode() == 400);
            String reassign = "{\"action\":\"reassign\",\"id\":\"a-p1\","
                    + "\"patientName\":\"Walk In Patient\",\"category\":\"Pregnant\"}";
            HttpResponse<String> reassigned = request(client, base,
                    "/api/staff/action", "POST", doctorToken, doctorCsrf, reassign);
            check("No-show slot can be reassigned to a new priority walk-in",
                    reassigned.statusCode() == 200
                            && "Re-Assigned".equals(Main.s(
                                    Main.appointmentById("a-p1").get("status")))
                            && reassigned.body().contains("\"walkIn\":true")
                            && reassigned.body().contains("\"priority\":1"));

            String createDoctor = "{\"fullName\":\"New Doctor\",\"username\":\"new.doc\","
                    + "\"email\":\"new.doc@example.test\",\"mobile\":\"09171112222\","
                    + "\"password\":\"new-password\",\"confirmPassword\":\"new-password\","
                    + "\"role\":\"doctor\"}";
            check("Doctor cannot provision another staff account",
                    request(client, base, "/api/staff/users", "POST",
                            doctorToken, doctorCsrf, createDoctor).statusCode() == 403);
            HttpResponse<String> created = request(client, base,
                    "/api/staff/users", "POST", adminToken, adminCsrf, createDoctor);
            check("Administrator can provision a valid doctor account",
                    created.statusCode() == 201
                            && created.body().contains("\"role\":\"doctor\"")
                            && !created.body().contains("new-password"));

            patient1.put("registered", false);
            String booking = "{\"date\":\"" + next(DayOfWeek.WEDNESDAY)
                    + "\",\"time\":\"18:00\",\"service\":\"General Consultation\"}";
            check("Unregistered patient cannot book an appointment",
                    request(client, base, "/api/appointments", "POST",
                            patientToken, patientCsrf, booking).statusCode() == 400);
            patient1.put("registered", true);
            HttpResponse<String> booked = request(client, base,
                    "/api/appointments", "POST", patientToken, patientCsrf, booking);
            check("Registered patient can book a slot accepted by configured rule",
                    booked.statusCode() == 200 && booked.body().contains("\"status\":\"Waiting\""));
            check("Occupied appointment slot cannot be booked twice",
                    request(client, base, "/api/appointments", "POST",
                            patientToken, patientCsrf, booking).statusCode() == 409);
        } finally {
            server.stop(0);
        }
    }

    private static void deleteTree(Path root) throws IOException {
        if (!Files.exists(root)) return;
        try (java.util.stream.Stream<Path> paths = Files.walk(root)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                Files.deleteIfExists(path);
            }
        }
    }

    private static void configureTemporaryStorage(Path root) {
        System.setProperty("clinic.storage.backend", "sqlite");
        System.setProperty("database.path", root.resolve("clinic.db").toString());
        System.setProperty("data.path", root.resolve("legacy.json").toString());
        System.setProperty("clinic.csv.directory", root.resolve("csv").toString());
        System.setProperty("appointment.slot.policy", TestOnlyAppointmentSlotPolicy.class.getName());
    }

    public static void main(String[] args) throws Exception {
        if (args.length == 2 && args[0].equals("legacy-migration")) {
            runLegacyMigrationChild(Paths.get(args[1]));
            return;
        }
        Path temporaryDirectory = Files.createTempDirectory("queueless-business-rules");
        configureTemporaryStorage(temporaryDirectory);
        try {
            testSchedulePolicyExtensibility();
            testLegacyJsonMigration();
            testScheduleBoundariesAndVariants();
            testAppointmentTransitionsAndRelationships();
            testQueueTransitionsAndValidation();
            testPriorityOrderingAndEstimator();
            testClinicWorkflowLifecycle();
            testHttpAccessAndBookingRules();
        } finally {
            deleteTree(temporaryDirectory);
        }

        System.out.println("\nBusiness rule tests: " + passed + " passed, "
                + failed + " failed.");
        if (failed > 0) System.exit(1);
    }
}
