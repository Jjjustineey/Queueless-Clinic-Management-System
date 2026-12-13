
import com.sun.net.httpserver.*;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.*;
import java.security.spec.KeySpec;
import java.time.*;
import java.time.format.*;
import java.util.*;
import java.util.concurrent.*;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;

public class Main {

    static final Path ROOT = Paths.get(System.getProperty("user.dir")).toAbsolutePath();

    static final Path DATA = Paths.get(
        System.getProperty("data.path", ROOT.resolve("data/store.json").toString())
    ).toAbsolutePath().normalize();

    static final int PORT = parsePort(System.getProperty("port", "8080"));

    static final Object DB_LOCK = new Object();
    static final SecureRandom RANDOM = new SecureRandom();

    static final String ADMIN_BOOTSTRAP_PASSWORD = bootstrapPassword("clinic.admin.password");
    static final String DOCTOR_BOOTSTRAP_PASSWORD = bootstrapPassword("clinic.doctor.password");

    static Map<String, Object> db = new LinkedHashMap<>();
    static final PasswordHasher PASSWORD_HASHER = new BcryptPasswordHasher();
    static final SessionManager SESSION_MANAGER = new InMemorySessionManager(30 * 60);
    static final CsrfProtection CSRF_PROTECTION = new CsrfProtection();
    static final ResetCodeService RESET_CODES = new InMemoryResetCodeService(10 * 60);
    static final NotificationDelivery RESET_NOTIFIER = new DemoNotificationDelivery();
    static final WaitingTimeEstimator WAITING_TIME_ESTIMATOR = new QueueWaitingTimeEstimator();
    static final String STORAGE_BACKEND = System.getProperty("clinic.storage.backend", "sqlite");
    static final Path DATABASE = Paths.get(
            System.getProperty("database.path", ROOT.resolve("data/clinic.db").toString()))
            .toAbsolutePath().normalize();
    static final Path CSV_DIRECTORY = Paths.get(
            System.getProperty("clinic.csv.directory", ROOT.resolve("data/csv").toString()))
            .toAbsolutePath().normalize();
    static final Path STORAGE_PATH = STORAGE_BACKEND.equalsIgnoreCase("json") ? DATA : DATABASE;
    static final DocumentRepository DOCUMENT_REPOSITORY = createDocumentRepository();
    static final CsvDataStorage CSV_DATA_STORAGE = new CsvDataStorage(CSV_DIRECTORY);
    static final BackupService BACKUP_SERVICE = new DirectoryBackupService(
            STORAGE_PATH,
            ROOT.resolve("backups"));
    static AuditLogger AUDIT_LOGGER;
    static final AppointmentSlotPolicy APPOINTMENT_SLOT_POLICY = AppointmentSlotPolicies.createConfigured();

    @SuppressWarnings("unchecked")
    static Map<String, Object> map(Object o) {
        return o instanceof Map
            ? (Map<String, Object>) o
            : new LinkedHashMap<>();
    }

    @SuppressWarnings("unchecked")
    static List<Object> list(Object o) {
        return o instanceof List
            ? (List<Object>) o
            : new ArrayList<>();
    }

    static String s(Object o) {
        return o == null ? "" : String.valueOf(o);
    }

    static Map<String, Object> obj(Object... a) {
        Map<String, Object> m = new LinkedHashMap<>();

        for (int i = 0; i < a.length; i += 2) {
            m.put((String) a[i], a[i + 1]);
        }

        return m;
    }

    static DocumentRepository createDocumentRepository() {
        if (STORAGE_BACKEND.equalsIgnoreCase("json")) {
            return new JsonDocumentRepository(DATA);
        }
        if (STORAGE_BACKEND.equalsIgnoreCase("sqlite")) {
            return new SQLiteDocumentRepository(DATABASE);
        }
        throw new IllegalArgumentException("Unsupported clinic.storage.backend: " + STORAGE_BACKEND);
    }

    static synchronized void save() {
        try {
            ensureDatabaseShape();
            DOCUMENT_REPOSITORY.save(db);
        } catch (RuntimeException exception) {
            throw new IllegalStateException("Could not save clinic data", exception);
        }
        try {
            CSV_DATA_STORAGE.save(db);
        } catch (CsvDataStorage.CsvStorageException exception) {
            System.err.println("CSV snapshot warning: SQLite data was saved, but "
                    + exception.getMessage());
        }
    }

    static synchronized void load() {
        try {
            db = DOCUMENT_REPOSITORY.load();

            if (STORAGE_BACKEND.equalsIgnoreCase("sqlite")
                    && db.isEmpty() && Files.exists(DATA)) {
                Object parsed = Json.parse(
                    Files.readString(DATA, StandardCharsets.UTF_8)
                );

                if (!(parsed instanceof Map)) {
                    throw new IllegalArgumentException(
                        "Database root must be an object"
                    );
                }
                db = map(parsed);
                DOCUMENT_REPOSITORY.save(db);
                Files.deleteIfExists(DATA);
            }

            ensureDatabaseShape();
            int importedCsvRecords = CSV_DATA_STORAGE.loadInto(db);
            if (importedCsvRecords > 0) {
                DOCUMENT_REPOSITORY.save(db);
                System.out.println("Imported " + importedCsvRecords
                        + " CSV patient/appointment records into SQLite.");
            }
            AUDIT_LOGGER = new JsonAuditLogger(db);

        } catch (Exception e) {
            throw new IllegalStateException(
                    "Clinic data could not be loaded; existing data was not replaced.", e);
        }

        if (list(db.get("users")).isEmpty()) {
            addUser(
                "Clinic Administrator",
                "admin",
                "admin@clinic.local",
                "09170000000",
                ADMIN_BOOTSTRAP_PASSWORD,
                "admin"
            );

            addUser(
                "Dr. Santos",
                "doctor",
                "doctor@clinic.local",
                "09170000001",
                DOCTOR_BOOTSTRAP_PASSWORD,
                "doctor"
            );

            save();
        }
    }

    static String hash(String x) {
        return PASSWORD_HASHER.hash(x);
    }

    static String bootstrapPassword(String propertyName) {
        String configured = System.getProperty(propertyName);
        if (configured == null) {
            configured = System.getenv(propertyName.toUpperCase(Locale.ROOT).replace('.', '_'));
        }
        if (configured != null && configured.length() >= 12) return configured;
        return "C-" + UUID.randomUUID().toString().replace("-", "");
    }

    static boolean hasConfiguredBootstrapPassword(String propertyName) {
        return System.getProperty(propertyName) != null
                || System.getenv(propertyName.toUpperCase(Locale.ROOT).replace('.', '_')) != null;
    }

    static synchronized Map<String, Object> addUser(
        String name,
        String username,
        String email,
        String mobile,
        String pass,
        String role
    ) {
        role = normalizeRole(role);
        Map<String, Object> u = obj(
            "id", UUID.randomUUID().toString(),
            "fullName", name,
            "username", username,
            "email", email,
            "mobile", mobile,
            "password", hash(pass),
            "role", role,
            "createdAt", Instant.now().toString()
        );

        list(db.get("users")).add(u);

        return u;
    }

    static void activity(String msg) {
        list(db.get("activities")).add(
            0,
            obj(
                "message", msg,
                "time", LocalDateTime.now().format(
                    DateTimeFormatter.ofPattern("h:mm a")
                )
            )
        );

        if (AUDIT_LOGGER != null) {
            AUDIT_LOGGER.record("SYSTEM", msg, "");
        }

        List<Object> a = list(db.get("activities"));

        while (a.size() > 30) {
            a.remove(a.size() - 1);
        }
    }

    static void activity(String actor, String action, String affectedRecord) {
        String message = action + (affectedRecord == null || affectedRecord.isBlank()
                ? "" : " [" + affectedRecord + "]");
        list(db.get("activities")).add(0, obj(
                "message", msgWithActor(actor, message),
                "time", LocalDateTime.now().format(DateTimeFormatter.ofPattern("h:mm a"))));
        List<Object> entries = list(db.get("activities"));
        while (entries.size() > 30) entries.remove(entries.size() - 1);
        if (AUDIT_LOGGER != null) {
            AUDIT_LOGGER.record(actor == null || actor.isBlank() ? "SYSTEM" : actor,
                    action, affectedRecord == null ? "" : affectedRecord);
        }
    }

    private static String msgWithActor(String actor, String message) {
        return (actor == null || actor.isBlank() ? "System" : actor) + ": " + message;
    }

    static void send(
        HttpExchange x,
        int status,
        Object body
    ) throws IOException {

        byte[] b = Json.stringify(body).getBytes(StandardCharsets.UTF_8);

        x.getResponseHeaders().set(
            "Content-Type",
            "application/json; charset=utf-8"
        );

        x.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        x.getResponseHeaders().set(
            "Access-Control-Allow-Headers",
            "Content-Type"
        );

        x.getResponseHeaders().set(
            "Access-Control-Allow-Methods",
            "GET,POST,PUT,DELETE,OPTIONS"
        );

        x.sendResponseHeaders(status, b.length);
        x.getResponseBody().write(b);
        x.close();
    }

    static Map<String, Object> body(HttpExchange x) throws IOException {
        String raw = new String(
            x.getRequestBody().readAllBytes(),
            StandardCharsets.UTF_8
        ).trim();

        if (
            raw.isBlank()
            || !raw.startsWith("{")
            || !raw.endsWith("}")
        ) {
            throw new IllegalArgumentException(
                "Malformed JSON request."
            );
        }

        Object parsed = Json.parse(raw);

        if (!(parsed instanceof Map)) {
            throw new IllegalArgumentException(
                "Malformed JSON request."
            );
        }

        return map(parsed);
    }

    static String cookie(HttpExchange x, String key) {
        String c = x.getRequestHeaders().getFirst("Cookie");

        if (c != null) {
            for (String p : c.split(";")) {
                String[] kv = p.trim().split("=", 2);

                if (kv.length == 2 && kv[0].equals(key)) {
                    return kv[1];
                }
            }
        }

        return "";
    }

    static boolean requiresCsrf(String path, String method) {
        if (!List.of("POST", "PUT", "PATCH", "DELETE").contains(method)) return false;
        return !List.of(
                "/api/auth/signup",
                "/api/auth/staff-signup",
                "/api/auth/login",
                "/api/auth/forgot",
                "/api/auth/reset"
        ).contains(path);
    }

    static String sessionCookieAttributes() {
        String attributes = "Path=/; HttpOnly; SameSite=Lax";
        if (httpsConfigured()) attributes += "; Secure";
        return attributes;
    }

    static boolean httpsConfigured() {
        return !s(System.getProperty("clinic.https.keystore")).isBlank()
                && !s(System.getProperty("clinic.https.keystore.password")).isBlank();
    }

    static Map<String, Object> user(HttpExchange x) {
        String token = cookie(x, "ql_session");

        if (token.isBlank()) {
            return null;
        }

        String id = SESSION_MANAGER.userId(token);

        return id == null ? null : findUser(id);
    }

    static Map<String, Object> findUser(String id) {
        for (Object o : list(db.get("users"))) {
            Map<String, Object> u = map(o);

            if (s(u.get("id")).equals(id)) {
                return u;
            }
        }

        return null;
    }

    static Map<String, Object> findPatientRecord(String id) {
        Map<String, Object> account = findUser(id);
        if (patient(account)) return account;

        for (Object value : list(db.get("patientRecords"))) {
            Map<String, Object> record = map(value);
            if (s(record.get("id")).equals(id)) return record;
        }
        return null;
    }

    static Patient patientForUser(Map<String, Object> user, String category) {
        String info = "Age: " + s(user.get("age")) + ", sex: " + s(user.get("sex"));
        return PatientFactory.create(
            s(user.get("id")), s(user.get("fullName")), s(user.get("username")),
            s(user.get("email")), s(user.get("mobile")), s(user.get("password")),
            info, category
        );
    }

    static Patient walkInPatient(String id, String name, String category) {
        return PatientFactory.create(
            id, name, id, id + "@walkin.invalid", "not-provided", "not-stored",
            "Walk-in patient", category
        );
    }

    static Map<String, Object> safeUser(Map<String, Object> u) {
        return obj(
            "id", u.get("id"),
            "fullName", u.get("fullName"),
            "username", u.get("username"),
            "email", u.get("email"),
            "mobile", u.get("mobile"),
            "role", normalizeRole(s(u.get("role")))
        );
    }

    static String normalizeRole(String role) {
        if (role == null) return "";
        return switch (role.trim().toLowerCase(Locale.ROOT)) {
            case "patient" -> "patient";
            case "admin", "staff", "clinic_staff", "clinic-staff" -> "admin";
            case "doctor" -> "doctor";
            default -> "";
        };
    }

    static boolean patient(Map<String, Object> u) {
        return u != null && normalizeRole(s(u.get("role"))).equals("patient");
    }

    static boolean legacyStaffRole(String role) {
        String value = role == null ? "" : role.trim().toLowerCase(Locale.ROOT);
        return value.equals("staff") || value.equals("clinic_staff")
            || value.equals("clinic-staff");
    }

    static boolean staff(Map<String, Object> u) {
        String role = u == null ? "" : normalizeRole(s(u.get("role")));
        return role.equals("admin") || role.equals("doctor");
    }

    static boolean admin(Map<String, Object> u) {
        return u != null && s(u.get("role")).trim().equalsIgnoreCase("admin");
    }

    static Map<String, Object> appointmentById(String id) {
        for (Object o : list(db.get("appointments"))) {
            Map<String, Object> a = map(o);

            if (s(a.get("id")).equals(id)) {
                return a;
            }
        }

        return null;
    }

    static String normalizedDate(Object raw) {
        String value = s(raw).trim();
        try {
            return LocalDate.parse(value).toString();
        } catch (DateTimeParseException exception) {
            return value;
        }
    }

    static String normalizedTime(Object raw) {
        String value = s(raw).trim();
        try {
            return LocalTime.parse(value).toString();
        } catch (DateTimeParseException exception) {
            return value;
        }
    }

    static boolean slotIsOccupied(String date, String time) {
        String wantedDate = normalizedDate(date);
        String wantedTime = normalizedTime(time);
        for (Object value : list(db.get("appointments"))) {
            Map<String, Object> appointment = map(value);
            if (!wantedDate.equals(normalizedDate(appointment.get("date")))
                    || !wantedTime.equals(normalizedTime(appointment.get("time")))) continue;
            String status = s(appointment.get("status"));
            if (!status.equals("Cancelled") && !status.equals("No-Show")
                    && !status.equals("Re-Assigned")) return true;
        }
        return false;
    }

    static int storedInteger(Object raw, int fallback) {
        if (raw instanceof Number) {
            double number = ((Number) raw).doubleValue();
            if (Double.isFinite(number) && number == Math.rint(number)
                    && number >= Integer.MIN_VALUE && number <= Integer.MAX_VALUE) return (int) number;
            return fallback;
        }
        try {
            return Integer.parseInt(s(raw).trim());
        } catch (NumberFormatException exception) {
            return fallback;
        }
    }

    static Map<String, Object> nextWaitingAppointment() {
        Map<String, Object> next = null;
        for (Object value : list(db.get("appointments"))) {
            Map<String, Object> candidate = map(value);
            if (!s(candidate.get("status")).equals("Waiting")) continue;
            if (next == null || compareQueueOrder(candidate, next) < 0) next = candidate;
        }
        return next;
    }

    static int compareQueueOrder(Map<String, Object> left, Map<String, Object> right) {
        int byPriority = Integer.compare(storedInteger(right.get("priority"), 0),
                storedInteger(left.get("priority"), 0));
        if (byPriority != 0) return byPriority;
        int leftQueue = storedInteger(left.get("queue"), Integer.MAX_VALUE);
        int rightQueue = storedInteger(right.get("queue"), Integer.MAX_VALUE);
        if (leftQueue <= 0) leftQueue = Integer.MAX_VALUE;
        if (rightQueue <= 0) rightQueue = Integer.MAX_VALUE;
        int byQueueNumber = Integer.compare(leftQueue, rightQueue);
        if (byQueueNumber != 0) return byQueueNumber;
        int byCreatedAt = s(left.get("createdAt")).compareTo(s(right.get("createdAt")));
        if (byCreatedAt != 0) return byCreatedAt;
        return s(left.get("id")).compareTo(s(right.get("id")));
    }
    static String date(Object o) {
        return s(o);
    }

    static int queuePriority(QueuePriorityPolicy policy) {
        return policy.getQueuePriority();
    }

    static boolean validSlot(String d, String t) {
        if (d == null || t == null) return false;
        try {
            LocalDate date = LocalDate.parse(d);
            LocalTime time = LocalTime.parse(t);
            if (date.isBefore(LocalDate.now())) return false;
            if (date.equals(LocalDate.now()) && time.isBefore(LocalTime.now())) return false;
            return APPOINTMENT_SLOT_POLICY.isAvailable(date, time);
        } catch (DateTimeParseException exception) {
            return false;
        }
    }

    static List<Object> scheduleResponse() {
        List<Object> response = new ArrayList<>();
        for (ClinicScheduleInfo schedule : APPOINTMENT_SLOT_POLICY.scheduleInformation()) {
            response.add(obj(
                    "day", schedule.day().getDisplayName(
                            java.time.format.TextStyle.FULL, Locale.ENGLISH
                    ),
                    "hours", formatHours(schedule.openingTime(), schedule.closingTime()),
                    "lunchBreak", schedule.closingTime().isAfter(
                            LocalTime.parse(schedule.lunchBreak().split("-")[0].trim())
                    )
                            ? formatLunchBreak(schedule.lunchBreak())
                            : null,
                    "slots", schedule.availableSlots().stream()
                            .map(Main::formatTime)
                            .toList(),
                    "slotValues", schedule.availableSlots().stream()
                            .map(LocalTime::toString)
                            .toList()
            ));
        }
        return response;
    }

    static String formatHours(LocalTime opening, LocalTime closing) {
        return formatTime(opening) + " – " + formatTime(closing);
    }

    static String formatLunchBreak(String lunchBreak) {
        String[] parts = lunchBreak.split("-");
        return formatHours(LocalTime.parse(parts[0].trim()), LocalTime.parse(parts[1].trim()));
    }

    static String formatTime(LocalTime time) {
        return time.format(DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH));
    }

    static synchronized void handle(HttpExchange x) throws IOException {
        String path = x.getRequestURI().getPath();
        String method = x.getRequestMethod();

        if (method.equals("OPTIONS")) {
            send(x, 204, obj());
            return;
        }

        try {
            if (path.startsWith("/api/")) {
                Map<String, Object> b =
                    method.equals("GET")
                    ? new LinkedHashMap<>()
                    : body(x);

                Map<String, Object> u = findUser(
                    SESSION_MANAGER.userId(cookie(x, "ql_session"))
                );

                if (path.equals("/api/security/csrf") && method.equals("GET")) {
                    if (u == null) {
                        send(x, 401, obj("error", "Please log in to continue."));
                        return;
                    }
                    String sessionToken = cookie(x, "ql_session");
                    send(x, 200, obj("csrfToken", CSRF_PROTECTION.createToken(sessionToken)));
                    return;
                }

                if (requiresCsrf(path, method)) {
                    String sessionToken = cookie(x, "ql_session");
                    String csrfToken = s(x.getRequestHeaders().getFirst("X-CSRF-Token"));
                    if (!CSRF_PROTECTION.isValid(sessionToken, csrfToken)) {
                        send(x, 403, obj("error", "Invalid CSRF token."));
                        return;
                    }
                }

                if (path.equals("/api/admin/backup") && method.equals("POST")) {
                    if (!admin(u)) {
                        send(x, 403, obj("error", "Administrator access only."));
                        return;
                    }
                    java.nio.file.Path backup = BACKUP_SERVICE.createBackup();
                    boolean verified = BACKUP_SERVICE.verify(backup);
                    if (!verified) {
                        send(x, 500, obj("error", "Backup verification failed."));
                        return;
                    }
                    activity(s(u.get("username")), "Administrator created and verified a database backup",
                            backup.getFileName().toString());
                    save();
                    send(x, 200, obj("verified", true, "fileName", backup.getFileName().toString()));
                    return;
                }

                if (
                    (path.equals("/api/auth/signup") && !method.equals("POST"))
                    || (path.equals("/api/auth/staff-signup") && !method.equals("POST"))
                    || (path.equals("/api/auth/login") && !method.equals("POST"))
                    || (path.equals("/api/auth/logout") && !method.equals("POST"))
                    || (path.equals("/api/auth/me") && !method.equals("GET"))
                    || (path.equals("/api/auth/forgot") && !method.equals("POST"))
                    || (path.equals("/api/auth/reset") && !method.equals("POST"))
                    || (path.equals("/api/schedules") && !method.equals("GET"))
                    || (
                        path.equals("/api/patient/profile")
                        && !List.of("GET", "POST").contains(method)
                    )
                    || (
                        path.equals("/api/appointments")
                        && !List.of("GET", "POST").contains(method)
                    )
                    || (
                        path.equals("/api/appointments/cancel")
                        && !method.equals("POST")
                    )
                    || (
                        path.equals("/api/staff/dashboard")
                        && !method.equals("GET")
                    )
                    || (
                        path.equals("/api/staff/queue")
                        && !method.equals("GET")
                    )
                    || (
                        path.equals("/api/staff/action")
                        && !method.equals("POST")
                    )
                    || (
                        path.equals("/api/staff/walkin")
                        && !method.equals("POST")
                    )
                    || (
                        path.equals("/api/staff/patients")
                        && !method.equals("GET")
                    )
                    || (
                        path.equals("/api/staff/users")
                        && !method.equals("POST")
                    )
                ) {
                    send(x, 405, obj("error", "Method not allowed."));
                    return;
                }

                if (path.equals("/api/schedules") && method.equals("GET")) {
                    send(x, 200, obj("schedules", scheduleResponse()));
                    return;
                }

                // SIGNUP
                if (
                    path.equals("/api/auth/signup")
                    && method.equals("POST")
                ) {
                    String role = normalizeRole(s(b.get("role")));
                    if (!role.equals("patient")) {
                        send(x, 403, obj("error", "Staff accounts must be created by an administrator."));
                        return;
                    }

                    String fullName = s(b.get("fullName")).trim();
                    String username = s(b.get("username")).trim();
                    String email = s(b.get("email"))
                        .trim()
                        .toLowerCase(Locale.ROOT);

                    String mobile = s(b.get("mobile")).trim();
                    String password = s(b.get("password"));
                    String confirmation = s(b.get("confirmPassword"));

                    validateAccountFields(
                        fullName,
                        username,
                        email,
                        mobile,
                        password,
                        confirmation
                    );

                    for (Object z : list(db.get("users"))) {
                        Map<String, Object> v = map(z);

                        if (
                            email.equalsIgnoreCase(s(v.get("email")))
                            || mobile.equals(s(v.get("mobile")))
                            || username.equalsIgnoreCase(s(v.get("username")))
                        ) {
                            send(
                                x,
                                409,
                                obj(
                                    "error",
                                    "Email, mobile number, or username is already registered."
                                )
                            );
                            return;
                        }
                    }

                    Map<String, Object> nu = addUser(
                        fullName,
                        username,
                        email,
                        mobile,
                        password,
                        role
                    );

                    String token = SESSION_MANAGER.create(s(nu.get("id")));

                    x.getResponseHeaders().add(
                        "Set-Cookie",
                        "ql_session=" + token
                            + "; " + sessionCookieAttributes()
                    );

                    activity(s(nu.get("username")), "Patient account registered",
                            s(nu.get("id")));
                    save();

                    send(x, 200, obj("user", safeUser(nu)));
                    return;
                }

                // STAFF SIGNUP: AN EXISTING ADMIN MUST AUTHORIZE THE ROLE GRANT.
                if (path.equals("/api/auth/staff-signup") && method.equals("POST")) {
                    String role = normalizeRole(s(b.get("role")));
                    if (!role.equals("admin") && !role.equals("doctor")) {
                        send(x, 400, obj("error", "Choose Admin or Doctor for a staff account."));
                        return;
                    }

                    String adminIdentity = s(b.get("adminIdentity")).trim();
                    String adminPassword = s(b.get("adminPassword"));
                    boolean authorized = false;
                    for (Object item : list(db.get("users"))) {
                        Map<String, Object> existing = map(item);
                        boolean identityMatches = s(existing.get("email")).equalsIgnoreCase(adminIdentity)
                            || s(existing.get("mobile")).equals(adminIdentity)
                            || s(existing.get("username")).equalsIgnoreCase(adminIdentity);
                        if (admin(existing) && identityMatches
                                && verifyPassword(existing, adminPassword)) {
                            authorized = true;
                            break;
                        }
                    }
                    if (!authorized) {
                        send(x, 403, obj("error", "Valid Admin credentials are required to create staff accounts."));
                        return;
                    }

                    String fullName = s(b.get("fullName")).trim();
                    String username = s(b.get("username")).trim();
                    String email = s(b.get("email")).trim().toLowerCase(Locale.ROOT);
                    String mobile = s(b.get("mobile")).trim();
                    String password = s(b.get("password"));
                    validateAccountFields(fullName, username, email, mobile,
                        password, s(b.get("confirmPassword")));

                    for (Object item : list(db.get("users"))) {
                        Map<String, Object> existing = map(item);
                        if (email.equalsIgnoreCase(s(existing.get("email")))
                                || mobile.equals(s(existing.get("mobile")))
                                || username.equalsIgnoreCase(s(existing.get("username")))) {
                            send(x, 409, obj("error", "Email, mobile number, or username is already registered."));
                            return;
                        }
                    }

                    Map<String, Object> created = addUser(
                        fullName, username, email, mobile, password, role
                    );
                    activity(adminIdentity, role.equals("admin") ? "Admin account created" : "Doctor account created",
                            s(created.get("id")));
                    save();
                    send(x, 201, obj("user", safeUser(created)));
                    return;
                }

                // LOGIN
                if (
                    path.equals("/api/auth/login")
                    && method.equals("POST")
                ) {
                    String identity = s(b.get("identity")).toLowerCase();
                    String role = normalizeRole(s(b.get("role")));
                    if (role.isBlank()) {
                        send(x, 400, obj("error", "Choose a valid account role."));
                        return;
                    }

                    Map<String, Object> found = null;

                    for (Object z : list(db.get("users"))) {
                        Map<String, Object> v = map(z);

                        if (
                            (
                                s(v.get("email")).equalsIgnoreCase(identity)
                                || s(v.get("mobile")).equals(identity)
                                || s(v.get("username")).equalsIgnoreCase(identity)
                            )
                            && verifyPassword(v, s(b.get("password")))
                            && (normalizeRole(s(v.get("role"))).equals(role)
                                && !legacyStaffRole(s(v.get("role"))))
                        ) {
                            found = v;
                            break;
                        }
                    }

                    if (found == null) {
                        send(
                            x,
                            401,
                            obj("error", "Incorrect login details or account type.")
                        );
                        return;
                    }

                    String token = SESSION_MANAGER.create(s(found.get("id")));
                    activity(s(found.get("username")), "Successful login",
                            s(found.get("id")));
                    save();

                    x.getResponseHeaders().add(
                        "Set-Cookie",
                        "ql_session=" + token
                            + "; " + sessionCookieAttributes()
                    );

                    send(x, 200, obj("user", safeUser(found)));
                    return;
                }

                // LOGOUT
                if (path.equals("/api/auth/logout")) {
                    String token = cookie(x, "ql_session");

                    SESSION_MANAGER.invalidate(token);
                    CSRF_PROTECTION.invalidate(token);
                    activity(u == null ? "SYSTEM" : s(u.get("username")), "Logout",
                            u == null ? "" : s(u.get("id")));

                    x.getResponseHeaders().add(
                        "Set-Cookie",
                        "ql_session=; Path=/; Max-Age=0; " + sessionCookieAttributes()
                    );

                    send(x, 200, obj("ok", true));
                    return;
                }

                // CURRENT USER
                if (path.equals("/api/auth/me")) {
                    send(
                        x,
                        200,
                        obj("user", u == null ? null : safeUser(u))
                    );
                    return;
                }

                // FORGOT PASSWORD
                if (
                    path.equals("/api/auth/forgot")
                    && method.equals("POST")
                ) {
                    String id = s(b.get("identity"));
                    boolean exists = false;

                    for (Object z : list(db.get("users"))) {
                        Map<String, Object> v = map(z);

                        if (
                            s(v.get("email")).equalsIgnoreCase(id)
                            || s(v.get("mobile")).equals(id)
                        ) {
                            exists = true;
                        }
                    }

                    if (exists) {
                        String code = RESET_CODES.create(id);
                        RESET_NOTIFIER.deliver(id,
                                "DEMO verification code: " + code
                                + ". This code expires in 10 minutes. No external email or SMS was sent.");
                        save();
                    }

                    send(
                        x,
                        200,
                        obj(
                            "message",
                            "If the account exists, demo mode logs a verification code on the server; no email or SMS is sent."
                        )
                    );
                    return;
                }

                // RESET PASSWORD
                if (
                    path.equals("/api/auth/reset")
                    && method.equals("POST")
                ) {
                    String id = s(b.get("identity"));
                    String code = s(b.get("code"));

                    if (!RESET_CODES.verify(id, code)) {
                        send(
                            x,
                            400,
                            obj("error", "Invalid verification code.")
                        );
                        return;
                    }

                    String newPassword = s(b.get("password"));

                    if (newPassword.length() < 6) {
                        send(
                            x,
                            400,
                            obj(
                                "error",
                                "Password must contain at least 6 characters."
                            )
                        );
                        return;
                    }

                    for (Object z : list(db.get("users"))) {
                        Map<String, Object> v = map(z);

                        if (
                            s(v.get("email")).equalsIgnoreCase(id)
                            || s(v.get("mobile")).equals(id)
                        ) {
                            v.put("password", hash(newPassword));
                        }
                    }

                    RESET_CODES.invalidate(id);
                    activity(id, "Password reset completed", id);
                    save();

                    send(x, 200, obj("ok", true));
                    return;
                }

                if (u == null) {
                    send(
                        x,
                        401,
                        obj("error", "Please log in to continue.")
                    );
                    return;
                }

                // ADMIN-ONLY STAFF ACCOUNT CREATION
                if (path.equals("/api/staff/users") && method.equals("POST")) {
                    if (!admin(u)) {
                        send(x, 403, obj("error", "Administrator access only."));
                        return;
                    }

                    String role = normalizeRole(s(b.get("role")));
                    if (!role.equals("admin") && !role.equals("doctor")) {
                        send(x, 400, obj("error", "Choose Admin or Doctor for a staff account."));
                        return;
                    }

                    String fullName = s(b.get("fullName")).trim();
                    String username = s(b.get("username")).trim();
                    String email = s(b.get("email")).trim().toLowerCase(Locale.ROOT);
                    String mobile = s(b.get("mobile")).trim();
                    String password = s(b.get("password"));
                    validateAccountFields(
                        fullName,
                        username,
                        email,
                        mobile,
                        password,
                        s(b.get("confirmPassword"))
                    );

                    for (Object item : list(db.get("users"))) {
                        Map<String, Object> existing = map(item);
                        if (email.equalsIgnoreCase(s(existing.get("email")))
                                || mobile.equals(s(existing.get("mobile")))
                                || username.equalsIgnoreCase(s(existing.get("username")))) {
                            send(x, 409, obj("error", "Email, mobile number, or username is already registered."));
                            return;
                        }
                    }

                    Map<String, Object> created = addUser(
                        fullName, username, email, mobile, password, role
                    );
                    activity(s(u.get("username")), role.equals("admin") ? "Admin account created" : "Doctor account created",
                            s(created.get("id")));
                    save();
                    send(x, 201, obj("user", safeUser(created)));
                    return;
                }

                // PATIENT PROFILE - SAVE
                if (
                    path.equals("/api/patient/profile")
                    && method.equals("POST")
                ) {
                    if (!patient(u)) {
                        send(x, 403, obj("error", "Patient access only."));
                        return;
                    }

                    if (!Boolean.TRUE.equals(b.get("consent"))) {
                        send(x, 400, obj("error", "Privacy notice acknowledgement is required."));
                        return;
                    }

                    int age = integerField(b, "age", 0, 130);
                    String sex = required(b, "sex");
                    String category = required(b, "category");
                    Patient patientType = patientForUser(u, category);

                    u.put("age", age);
                    u.put("sex", sex);
                    u.put("category", category);
                    u.put("priority", queuePriority(patientType));
                    u.put("registered", true);
                    u.put("privacyConsent", true);
                    u.put("privacyConsentAt", Instant.now().toString());

                    activity(s(u.get("username")), "Patient registration completed",
                            s(u.get("id")));
                    save();

                    send(
                        x,
                        200,
                        obj(
                            "user", safeUser(u),
                            "profile",
                            obj(
                                "age", u.get("age"),
                                "sex", u.get("sex"),
                                "category", u.get("category")
                            )
                        )
                    );
                    return;
                }

                // PATIENT PROFILE - GET
                if (
                    path.equals("/api/patient/profile")
                    && method.equals("GET")
                ) {
                    if (!patient(u)) {
                        send(x, 403, obj("error", "Patient access only."));
                        return;
                    }

                    send(
                        x,
                        200,
                        obj(
                            "user", safeUser(u),
                            "profile",
                            obj(
                                "age", u.get("age"),
                                "sex", u.get("sex"),
                                "category", u.get("category")
                            ),
                            "registered",
                            Boolean.TRUE.equals(u.get("registered"))
                        )
                    );
                    return;
                }

                // BOOK APPOINTMENT
                if (
                    path.equals("/api/appointments")
                    && method.equals("POST")
                ) {
                    if (!patient(u)) {
                        send(x, 403, obj("error", "Patient access only."));
                        return;
                    }

                    if (!Boolean.TRUE.equals(u.get("registered"))) {
                        send(
                            x,
                            400,
                            obj("error", "Complete patient registration first.")
                        );
                        return;
                    }

                    String d = normalizedDate(b.get("date"));
                    String t = normalizedTime(b.get("time"));
                    String service = s(b.get("service"));

                    if (!validSlot(d, t)) {
                        send(
                            x,
                            400,
                            obj(
                                "error",
                                "Choose an available appointment date and time."
                            )
                        );
                        return;
                    }

                    if (slotIsOccupied(d, t)) {
                        send(
                            x,
                            409,
                            obj("error", "That appointment slot is full. Please choose another time.")
                        );
                        return;
                    }
                    if (service.isBlank()) {
                        send(
                            x,
                            400,
                            obj("error", "Select a medical service.")
                        );
                        return;
                    }

                    int q = ((Number) db.get("nextQueue")).intValue();
                    Patient patientType = patientForUser(u, s(u.get("category")));
                    db.put("nextQueue", q + 1);

                    Map<String, Object> a = obj(
                        "id", UUID.randomUUID().toString(),
                        "patientId", u.get("id"),
                        "patientName", u.get("fullName"),
                        "category", u.get("category"),
                        "age", u.get("age"),
                        "sex", u.get("sex"),
                        "mobile", u.get("mobile"),
                        "email", u.get("email"),
                        "service", service,
                        "date", d,
                        "time", t,
                        "priority", queuePriority(patientType),
                        "queue", q,
                        "status", "Waiting",
                        "doctor", "To be assigned",
                        "createdAt", Instant.now().toString(),
                        "walkIn", false
                    );

                    list(db.get("appointments")).add(a);
                    a.put("estimatedWaitMinutes",
                            WAITING_TIME_ESTIMATOR.estimateMinutes(
                                    a, list(db.get("appointments"))));

                    activity(s(u.get("username")), "Appointment booked", s(a.get("id")));

                    save();

                    send(x, 200, obj("appointment", a));
                    return;
                }

                // GET APPOINTMENTS
                if (
                    path.equals("/api/appointments")
                    && method.equals("GET")
                ) {
                    List<Object> out = new ArrayList<>();

                    for (Object z : list(db.get("appointments"))) {
                        Map<String, Object> a = map(z);

                        if (
                            staff(u)
                            || s(a.get("patientId")).equals(s(u.get("id")))
                        ) {
                            a.put("estimatedWaitMinutes",
                                    WAITING_TIME_ESTIMATOR.estimateMinutes(
                                            a, list(db.get("appointments"))));
                            out.add(a);
                        }
                    }

                    send(x, 200, obj("appointments", out));
                    return;
                }

                // CANCEL APPOINTMENT
                if (
                    path.equals("/api/appointments/cancel")
                    && method.equals("POST")
                ) {
                    Map<String, Object> a = appointmentById(s(b.get("id")));

                    if (
                        a == null
                        || (
                            !staff(u)
                            && !s(a.get("patientId")).equals(s(u.get("id")))
                        )
                    ) {
                        send(x, 404, obj("error", "Appointment not found."));
                        return;
                    }

                    if (!s(a.get("status")).equals("Waiting")) {
                        send(
                            x,
                            400,
                            obj("error", "Only waiting appointments can be cancelled.")
                        );
                        return;
                    }

                    a.put("status", "Cancelled");
                    a.put("cancelledAt", Instant.now().toString());

                    activity(s(u.get("username")), "Appointment cancelled", s(a.get("id")));

                    save();

                    send(x, 200, obj("appointment", a));
                    return;
                }

                // STAFF DASHBOARD
                if (path.equals("/api/staff/dashboard")) {
                    if (!staff(u)) {
                        send(x, 403, obj("error", "Staff access only."));
                        return;
                    }

                    List<Object> ap = list(db.get("appointments"));

                    LocalDate today = LocalDate.now();

                    int todays = 0;
                    int in = 0;
                    int completed = 0;

                    Map<String, Integer> counts = new LinkedHashMap<>();

                    counts.put("No-Show", 0);
                    counts.put("Cancelled", 0);
                    counts.put("Completed", 0);
                    counts.put("Checking", 0);
                    counts.put("Waiting", 0);
                    counts.put("Re-Assigned", 0);

                    for (Object z : ap) {
                        Map<String, Object> a = map(z);

                        if (today.toString().equals(s(a.get("date")))) {
                            todays++;

                            String st = s(a.get("status"));

                            counts.put(
                                st,
                                counts.getOrDefault(st, 0) + 1
                            );

                            if (
                                st.equals("Waiting")
                                || st.equals("Checking")
                            ) {
                                in++;
                            }

                            if (st.equals("Completed")) {
                                completed++;
                            }
                        }
                    }

                    long totalPatients = list(db.get("users"))
                        .stream()
                        .filter(
                            z -> patient(map(z))
                        )
                        .count();

                    List<Object> activities = list(db.get("activities"));

                    send(
                        x,
                        200,
                        obj(
                            "totalPatients", totalPatients,
                            "todaysAppointments", todays,
                            "inQueue", in,
                            "completedToday", completed,
                            "counts", counts,
                            "activities",
                            activities.subList(
                                0,
                                Math.min(8, activities.size())
                            )
                        )
                    );
                    return;
                }

                // STAFF QUEUE
                if (
                    path.equals("/api/staff/queue")
                    && method.equals("GET")
                ) {
                    if (!staff(u)) {
                        send(x, 403, obj("error", "Staff access only."));
                        return;
                    }

                    send(
                        x,
                        200,
                        obj("appointments", list(db.get("appointments")))
                    );
                    return;
                }

                // STAFF APPOINTMENT ACTIONS
                if (
                    path.equals("/api/staff/action")
                    && method.equals("POST")
                ) {
                    if (!staff(u)) {
                        send(x, 403, obj("error", "Staff access only."));
                        return;
                    }

                    String action = s(b.get("action"));

                    if (action.equals("call-next")) {
                        Map<String, Object> next = nextWaitingAppointment();
                        if (next == null) {
                            send(x, 409, obj("error", "There are no waiting patients."));
                            return;
                        }
                        next.put("status", "Checking");
                        activity(s(u.get("username")), "Queue status changed to Checking",
                                s(next.get("id")));
                        save();
                        send(x, 200, obj("appointment", next));
                        return;
                    }

                    Map<String, Object> a = appointmentById(s(b.get("id")));
                    if (a == null) {
                        send(x, 404, obj("error", "Appointment not found."));
                        return;
                    }
                    String st = s(a.get("status"));

                    if (
                        action.equals("checking")
                        && st.equals("Waiting")
                    ) {
                        Map<String, Object> next = nextWaitingAppointment();
                        if (next != a) {
                            send(x, 409, obj("error", "Call the highest-priority waiting patient first."));
                            return;
                        }
                        a.put("status", "Checking");

                    } else if (
                        action.equals("complete")
                        && st.equals("Checking")
                    ) {
                        a.put("status", "Completed");

                    } else if (
                        action.equals("no-show")
                        && st.equals("Waiting")
                    ) {
                        a.put("status", "No-Show");

                    } else if (
                        action.equals("reassign")
                        && (
                            st.equals("Cancelled")
                            || st.equals("No-Show")
                        )
                    ) {
                        String patient = s(b.get("patientName"));

                        if (patient.isBlank()) {
                            send(
                                x,
                                400,
                                obj(
                                    "error",
                                    "Enter the walk-in patient's full name."
                                )
                            );
                            return;
                        }

                        if (slotIsOccupied(s(a.get("date")), s(a.get("time")))) {
                            send(x, 409, obj("error", "That released appointment slot has already been filled."));
                            return;
                        }

                        int q = ((Number) db.get("nextQueue")).intValue();
                        String walkInId = "walkin-" + UUID.randomUUID();
                        Patient patientType = walkInPatient(walkInId, patient, s(b.get("category")));
                        db.put("nextQueue", q + 1);

                        Map<String, Object> nw = obj(
                            "id", UUID.randomUUID().toString(),
                            "patientId", walkInId,
                            "patientName", patient,
                            "category", patientType.getCategory(),
                            "age", s(b.get("age")),
                            "sex", s(b.get("sex")),
                            "mobile", s(b.get("mobile")),
                            "email", "",
                            "service", a.get("service"),
                            "date", a.get("date"),
                            "time", a.get("time"),
                            "priority", queuePriority(patientType),
                            "queue", q,
                            "status", "Waiting",
                            "doctor", "To be assigned",
                            "createdAt", Instant.now().toString(),
                            "walkIn", true,
                            "reassignedFrom", a.get("id")
                        );

                        list(db.get("appointments")).add(nw);

                        a.put("reassignedTo", nw.get("id"));
                        a.put("status", "Re-Assigned");

                        activity(s(u.get("username")), "Released appointment slot reassigned",
                                s(a.get("id")));

                        save();

                        send(
                            x,
                            200,
                            obj(
                                "appointment", a,
                                "newAppointment", nw
                            )
                        );
                        return;

                    } else {
                        send(
                            x,
                            400,
                            obj(
                                "error",
                                "That action is not allowed for the current appointment status."
                            )
                        );
                        return;
                    }

                    activity(s(u.get("username")), "Queue status changed to " + s(a.get("status")),
                            s(a.get("id")));

                    save();

                    send(x, 200, obj("appointment", a));
                    return;
                }

                // WALK-IN REGISTRATION
                if (
                    path.equals("/api/staff/walkin")
                    && method.equals("POST")
                ) {
                    if (!staff(u)) {
                        send(x, 403, obj("error", "Staff access only."));
                        return;
                    }

                    String name = s(b.get("fullName"));

                    if (name.isBlank()) {
                        send(
                            x,
                            400,
                            obj("error", "Patient name is required.")
                        );
                        return;
                    }

                    String walkInId = "walkin-" + UUID.randomUUID();
                    Patient patientType = walkInPatient(walkInId, name, s(b.get("category")));
                    int q = ((Number) db.get("nextQueue")).intValue();
                    db.put("nextQueue", q + 1);

                    Map<String, Object> a = obj(
                        "id", UUID.randomUUID().toString(),
                        "patientId", walkInId,
                        "patientName", name,
                        "category", patientType.getCategory(),
                        "age", s(b.get("age")),
                        "sex", s(b.get("sex")),
                        "mobile", s(b.get("mobile")),
                        "email", "",
                        "service", s(b.get("service")),
                        "date", LocalDate.now().toString(),
                        "time", LocalTime.now().toString(),
                        "priority", queuePriority(patientType),
                        "queue", q,
                        "status", "Waiting",
                        "doctor", "To be assigned",
                        "createdAt", Instant.now().toString(),
                        "walkIn", true
                    );

                    list(db.get("appointments")).add(a);

                    activity(s(u.get("username")), "Walk-in patient registered",
                            s(a.get("id")));

                    save();

                    send(x, 200, obj("appointment", a));
                    return;
                }

                // STAFF PATIENT LIST
                if (
                    path.equals("/api/staff/patients")
                    && method.equals("GET")
                ) {
                    if (!staff(u)) {
                        send(x, 403, obj("error", "Staff access only."));
                        return;
                    }

                    List<Object> p = new ArrayList<>();
                    Map<String, Map<String, Object>> uniquePatients = new LinkedHashMap<>();

                    for (Object z : list(db.get("users"))) {
                        Map<String, Object> v = map(z);

                        if (patient(v)) {
                            uniquePatients.put(s(v.get("id")), v);
                        }
                    }
                    for (Object value : list(db.get("patientRecords"))) {
                        Map<String, Object> record = map(value);
                        uniquePatients.putIfAbsent(s(record.get("id")), record);
                    }
                    for (Map<String, Object> record : uniquePatients.values()) {
                        p.add(obj(
                                "id", record.get("id"),
                                "fullName", record.get("fullName"),
                                "age", record.get("age"),
                                "sex", record.get("sex"),
                                "mobile", record.get("mobile"),
                                "email", record.get("email"),
                                "category", record.get("category")));
                    }

                    send(x, 200, obj("patients", p));
                    return;
                }

                // STAFF VIEW PATIENT HISTORY
                if (
                    path.startsWith("/api/staff/patient/")
                    && method.equals("GET")
                ) {
                    if (!staff(u)) {
                        send(x, 403, obj("error", "Staff access only."));
                        return;
                    }

                    String id = path.substring(
                        "/api/staff/patient/".length()
                    );

                    Map<String, Object> p = findPatientRecord(id);

                    if (p == null) {
                        send(x, 404, obj("error", "Patient not found."));
                        return;
                    }

                    List<Object> hist = new ArrayList<>();

                    for (Object z : list(db.get("appointments"))) {
                        if (s(map(z).get("patientId")).equals(id)) {
                            hist.add(z);
                        }
                    }

                    send(
                        x,
                        200,
                        obj(
                            "patient",
                            obj(
                                "id", p.get("id"),
                                "fullName", p.get("fullName"),
                                "mobile", p.get("mobile"),
                                "email", p.get("email"),
                                "age", p.get("age"),
                                "sex", p.get("sex"),
                                "category", p.get("category")
                            ),
                            "history", hist
                        )
                    );
                    return;
                }

                send(
                    x,
                    404,
                    obj("error", "API endpoint not found.")
                );
                return;
            }

            // STATIC FILES
            String rel = path.equals("/")
                ? "index.html"
                : path.substring(1);

            Path publicRoot = ROOT.resolve("src/web").normalize();
            Path f = publicRoot.resolve(rel).normalize();

            if (
                !f.startsWith(publicRoot)
                || !Files.exists(f)
                || Files.isDirectory(f)
            ) {
                send(x, 404, obj("error", "Not found"));
                return;
            }

            String ct;

            if (rel.endsWith(".css")) {
                ct = "text/css";
            } else if (rel.endsWith(".js")) {
                ct = "application/javascript";
            } else if (rel.endsWith(".svg")) {
                ct = "image/svg+xml";
            } else if (rel.endsWith(".png")) {
                ct = "image/png";
            } else if (rel.endsWith(".jpg") || rel.endsWith(".jpeg")) {
                ct = "image/jpeg";
            } else if (rel.endsWith(".webp")) {
                ct = "image/webp";
            } else {
                ct = "text/html";
            }

            byte[] bytes = Files.readAllBytes(f);

            x.getResponseHeaders().set(
                "Content-Type",
                ct + "; charset=utf-8"
            );

            x.sendResponseHeaders(200, bytes.length);
            x.getResponseBody().write(bytes);
            x.close();

        } catch (IllegalArgumentException e) {
            send(x, 400, obj("error", e.getMessage()));

        } catch (Exception e) {
            e.printStackTrace();
            send(x, 500, obj("error", "Server error."));
        }
    }

    static HttpServer createServer(int port) throws Exception {
        InetSocketAddress address = new InetSocketAddress(InetAddress.getLoopbackAddress(), port);
        String keystorePath = System.getProperty("clinic.https.keystore");
        String keystorePassword = System.getProperty("clinic.https.keystore.password");
        if (keystorePath == null || keystorePath.isBlank()) {
            if (keystorePassword != null && !keystorePassword.isBlank()) {
                throw new IllegalArgumentException("HTTPS keystore path is required.");
            }
            return HttpServer.create(address, 0);
        }
        if (keystorePassword == null || keystorePassword.isBlank()) {
            throw new IllegalArgumentException("HTTPS keystore password is required.");
        }

        char[] password = keystorePassword.toCharArray();
        KeyStore keyStore = KeyStore.getInstance("PKCS12");
        try (FileInputStream input = new FileInputStream(keystorePath)) {
            keyStore.load(input, password);
        }
        KeyManagerFactory keyManagers = KeyManagerFactory.getInstance(
                KeyManagerFactory.getDefaultAlgorithm());
        keyManagers.init(keyStore, password);
        SSLContext sslContext = SSLContext.getInstance("TLS");
        sslContext.init(keyManagers.getKeyManagers(), null, new SecureRandom());

        HttpsServer httpsServer = HttpsServer.create(address, 0);
        httpsServer.setHttpsConfigurator(new HttpsConfigurator(sslContext));
        return httpsServer;
    }

    // START SERVER - AUTOMATIC PORT SELECTION
    public static void main(String[] args) throws Exception {
        load();

        HttpServer server = null;
        int actualPort = PORT;

        for (int i = 0; i <= 20; i++) {
            int tryPort = PORT + i;

            if (tryPort > 65535) {
                break;
            }

            try {
                server = createServer(tryPort);

                actualPort = tryPort;
                break;

            } catch (BindException e) {
                System.out.println(
                    "Port " + tryPort
                    + " is already in use. Trying another port..."
                );
            }
        }

        if (server == null) {
            throw new IOException(
                "No available port found. Please close another running server."
            );
        }

        server.createContext("/", Main::handle);
        server.setExecutor(Executors.newCachedThreadPool());
        server.start();

        System.out.println();
        System.out.println("======================================");
        System.out.println("          QUEUELESS CLINIC");
        System.out.println("======================================");
        System.out.println("Server started successfully!");
        System.out.println(
            "Website: "
            + (httpsConfigured() ? "https://localhost:" : "http://localhost:")
            + actualPort
        );
        System.out.println("--------------------------------------");
        System.out.println("Initial staff credentials:");
        if (!hasConfiguredBootstrapPassword("clinic.admin.password")) {
            System.out.println("Admin: admin@clinic.local / " + ADMIN_BOOTSTRAP_PASSWORD);
        } else {
            System.out.println("Admin: configured through environment/system property");
        }
        if (!hasConfiguredBootstrapPassword("clinic.doctor.password")) {
            System.out.println("Doctor: doctor@clinic.local / " + DOCTOR_BOOTSTRAP_PASSWORD);
        } else {
            System.out.println("Doctor: configured through environment/system property");
        }
        System.out.println("======================================");
        System.out.println();
    }

    static void ensureDatabaseShape() {
        if (!(db.get("users") instanceof List)) {
            db.put("users", new ArrayList<>());
        }

        if (!(db.get("patientRecords") instanceof List)) {
            db.put("patientRecords", new ArrayList<>());
        }

        if (!(db.get("appointments") instanceof List)) {
            db.put("appointments", new ArrayList<>());
        }

        if (!(db.get("activities") instanceof List)) {
            db.put("activities", new ArrayList<>());
        }

        if (!(db.get("nextQueue") instanceof Number)) {
            db.put("nextQueue", 1);
        }
    }

    static String required(
        Map<String, Object> b,
        String key
    ) {
        String value = s(b.get(key)).trim();

        if (value.isBlank()) {
            throw new IllegalArgumentException(
                key + " is required."
            );
        }

        return value;
    }

    static void validateAccountFields(
        String fullName,
        String username,
        String email,
        String mobile,
        String password,
        String confirmation
    ) {
        if (
            fullName.isBlank()
            || username.isBlank()
            || email.isBlank()
            || mobile.isBlank()
            || password.length() < 6
            || !password.equals(confirmation)
        ) {
            throw new IllegalArgumentException(
                "Please complete all fields. Passwords must match and contain at least 6 characters."
            );
        }

        if (!fullName.matches("[\\p{L} .'-]{2,100}")) {
            throw new IllegalArgumentException(
                "Enter a valid full name."
            );
        }

        if (!username.matches("[A-Za-z0-9_.-]{3,30}")) {
            throw new IllegalArgumentException(
                "Username must be 3-30 letters, numbers, dots, underscores, or hyphens."
            );
        }

        if (!email.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
            throw new IllegalArgumentException(
                "Enter a valid email address."
            );
        }

        if (!mobile.matches("[0-9+() -]{7,20}")) {
            throw new IllegalArgumentException(
                "Enter a valid mobile number."
            );
        }
    }

    static int integerField(
        Map<String, Object> b,
        String key,
        int min,
        int max
    ) {
        try {
            Object raw = b.get(key);

            int value = raw instanceof Number
                ? ((Number) raw).intValue()
                : Integer.parseInt(s(raw));

            if (
                raw instanceof Number
                && ((Number) raw).doubleValue() != value
            ) {
                throw new IllegalArgumentException(
                    "Invalid " + key + "."
                );
            }

            if (value < min || value > max) {
                throw new IllegalArgumentException(
                    "Invalid " + key + "."
                );
            }

            return value;

        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(
                "Invalid " + key + "."
            );
        }
    }

    static byte[] pbkdf2(
        String password,
        byte[] salt,
        int iterations,
        int bits
    ) throws GeneralSecurityException {

        KeySpec spec = new PBEKeySpec(
            password.toCharArray(),
            salt,
            iterations,
            bits
        );

        return SecretKeyFactory
            .getInstance("PBKDF2WithHmacSHA256")
            .generateSecret(spec)
            .getEncoded();
    }

    static boolean verifyPassword(
        Map<String, Object> user,
        String password
    ) {
        String stored = s(user.get("password"));

        if (stored.startsWith("pbkdf2$")) {
            boolean valid = new Pbkdf2PasswordHasher().verify(password, stored);
            if (valid) user.put("password", hash(password));
            return valid;
        }

        if (stored.startsWith("bcrypt$")) {
            return PASSWORD_HASHER.verify(password, stored);
        }

        return false;
    }

    static int parsePort(String value) {
        try {
            int port = Integer.parseInt(value);

            return port >= 1 && port <= 65535
                ? port
                : 8080;

        } catch (NumberFormatException e) {
            return 8080;
        }
    }

    // JSON HANDLING
    static class Json {

        static String stringify(Object o) {
            if (o == null) {
                return "null";
            }

            if (o instanceof String || o instanceof Character) {
                return "\"" + esc(String.valueOf(o)) + "\"";
            }

            if (o instanceof Number || o instanceof Boolean) {
                return o.toString();
            }

            if (o instanceof Map) {
                StringJoiner j = new StringJoiner(",", "{", "}");

                ((Map<?, ?>) o).forEach(
                    (k, v) -> j.add(
                        stringify(String.valueOf(k))
                        + ":"
                        + stringify(v)
                    )
                );

                return j.toString();
            }

            if (o instanceof Iterable) {
                StringJoiner j = new StringJoiner(",", "[", "]");

                for (Object v : (Iterable<?>) o) {
                    j.add(stringify(v));
                }

                return j.toString();
            }

            return stringify(String.valueOf(o));
        }

        static String esc(String s) {
            return s
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t");
        }

        static Object parse(String s) {
            return new Parser(s).value();
        }

        static class Parser {

            String s;
            int i = 0;

            Parser(String s) {
                this.s = s;
            }

            void ws() {
                while (
                    i < s.length()
                    && Character.isWhitespace(s.charAt(i))
                ) {
                    i++;
                }
            }

            Object value() {
                ws();

                if (i >= s.length()) {
                    return null;
                }

                char c = s.charAt(i);

                if (c == '{') {
                    return object();
                }

                if (c == '[') {
                    return array();
                }

                if (c == '"') {
                    return str();
                }

                if (s.startsWith("true", i)) {
                    i += 4;
                    return true;
                }

                if (s.startsWith("false", i)) {
                    i += 5;
                    return false;
                }

                if (s.startsWith("null", i)) {
                    i += 4;
                    return null;
                }

                int st = i;

                while (
                    i < s.length()
                    && "-0123456789.eE".indexOf(s.charAt(i)) >= 0
                ) {
                    i++;
                }

                try {
                    return Double.valueOf(s.substring(st, i));
                } catch (Exception e) {
                    return null;
                }
            }

            Map<String, Object> object() {
                Map<String, Object> m = new LinkedHashMap<>();

                i++;
                ws();

                while (
                    i < s.length()
                    && s.charAt(i) != '}'
                ) {
                    String k = str();

                    ws();
                    i++;

                    Object v = value();

                    m.put(k, v);

                    ws();

                    if (
                        i < s.length()
                        && s.charAt(i) == ','
                    ) {
                        i++;
                        ws();
                    } else {
                        break;
                    }
                }

                if (i < s.length()) {
                    i++;
                }

                return m;
            }

            List<Object> array() {
                List<Object> a = new ArrayList<>();

                i++;
                ws();

                while (
                    i < s.length()
                    && s.charAt(i) != ']'
                ) {
                    a.add(value());

                    ws();

                    if (
                        i < s.length()
                        && s.charAt(i) == ','
                    ) {
                        i++;
                        ws();
                    } else {
                        break;
                    }
                }

                if (i < s.length()) {
                    i++;
                }

                return a;
            }

            String str() {
                i++;

                StringBuilder b = new StringBuilder();

                while (i < s.length()) {
                    char c = s.charAt(i++);

                    if (c == '"') {
                        break;
                    }

                    if (c == '\\' && i < s.length()) {
                        char n = s.charAt(i++);

                        switch (n) {
                            case 'n':
                                b.append('\n');
                                break;

                            case 'r':
                                b.append('\r');
                                break;

                            case 't':
                                b.append('\t');
                                break;

                            default:
                                b.append(n);
                        }

                    } else {
                        b.append(c);
                    }
                }

                return b.toString();
            }
        }
    }
}
