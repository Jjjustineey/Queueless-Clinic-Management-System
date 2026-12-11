import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class ShouldRequirementsTest {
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

    public static void main(String[] args) throws Exception {
        PasswordHasher hasher = new Pbkdf2PasswordHasher(1200);
        String hash = hasher.hash("secret1");
        check("Password hash is not plaintext", !hash.equals("secret1") && hash.startsWith("pbkdf2$"));
        check("Password hash verifies correctly", hasher.verify("secret1", hash));
        check("Incorrect password is rejected", !hasher.verify("wrong", hash));

        PasswordHasher bcrypt = new BcryptPasswordHasher(4);
        String bcryptHash = bcrypt.hash("secret1");
        check("Bcrypt password hash is not plaintext", !bcryptHash.equals("secret1"));
        check("Bcrypt password verifies correctly", bcrypt.verify("secret1", bcryptHash));
        check("Bcrypt rejects incorrect password", !bcrypt.verify("wrong", bcryptHash));

        Map<String, Object> legacy = new LinkedHashMap<>();
        legacy.put("password", "plain-or-unsalted-legacy");
        check("Unsalted legacy password is not accepted", !Main.verifyPassword(legacy, "plain-or-unsalted-legacy"));

        SessionManager sessions = new InMemorySessionManager(1);
        String token = sessions.create("patient-1");
        check("Session is valid after creation", "patient-1".equals(sessions.userId(token)));
        sessions.invalidate(token);
        check("Logout invalidates session", sessions.userId(token) == null);

        InMemorySessionManager expiredSessions = new InMemorySessionManager(0);
        String expiredToken = expiredSessions.create("patient-2");
        check("Expired session is rejected", expiredSessions.userId(expiredToken) == null);

        ResetCodeService resets = new InMemoryResetCodeService(0);
        String code = resets.create("patient@example.com");
        check("Expired reset code is rejected", !resets.verify("patient@example.com", code));
        resets = new InMemoryResetCodeService(60);
        code = resets.create("patient@example.com");
        check("Correct reset code is accepted", resets.verify("patient@example.com", code));
        resets.invalidate("patient@example.com");
        check("Consumed reset code can be invalidated", !resets.verify("patient@example.com", code));

        CsrfProtection csrf = new CsrfProtection();
        String csrfToken = csrf.createToken("session-1");
        check("Matching CSRF token is accepted", csrf.isValid("session-1", csrfToken));
        check("Incorrect CSRF token is rejected", !csrf.isValid("session-1", "wrong"));
        csrf.invalidate("session-1");
        check("Logout invalidates CSRF token", !csrf.isValid("session-1", csrfToken));

        Map<String, Object> target = new LinkedHashMap<>();
        target.put("queue", 3);
        target.put("date", "2027-01-04");
        target.put("priority", 1);
        List<Object> appointments = java.util.Arrays.asList(
                Main.obj("queue", 1, "date", "2027-01-04", "status", "Waiting"),
                Main.obj("queue", 2, "date", "2027-01-04", "status", "Waiting"),
                Main.obj("queue", 3, "date", "2027-01-04", "status", "Waiting"));
        WaitingTimeEstimator estimator = new QueueWaitingTimeEstimator(30, 20);
        check("Priority waiting estimate is calculated", estimator.estimateMinutes(target, appointments) == 40);

        Map<String, Object> auditDocument = new LinkedHashMap<>();
        AuditLogger audit = new JsonAuditLogger(auditDocument);
        audit.record("admin-1", "STAFF_ACCOUNT_CREATED", "staff-1");
        List<Object> entries = (List<Object>) auditDocument.get("auditLog");
        check("Audit log records actor action and record", entries != null && entries.size() == 1);
        Map<String, Object> entry = Main.map(entries.get(0));
        check("Audit entry contains timestamp", entry.get("actor").equals("admin-1")
                && entry.get("action").equals("STAFF_ACCOUNT_CREATED")
                && entry.get("affectedRecord").equals("staff-1")
                && entry.get("time") != null);

        Path directory = Files.createTempDirectory("queueless-should");
        Path source = directory.resolve("clinic.db");
        Files.writeString(source, "test database");
        BackupService backup = new DirectoryBackupService(source, directory.resolve("backups"));
        Path backupFile = backup.createBackup();
        check("Backup is created and verified", Files.exists(backupFile) && backup.verify(backupFile));
        Files.writeString(backupFile, "modified backup");
        check("Backup verification detects modified contents", !backup.verify(backupFile));

        Path sqliteFile = directory.resolve("clinic-test.db");
        DocumentRepository repository = new SQLiteDocumentRepository(sqliteFile);
        Map<String, Object> stored = new LinkedHashMap<>();
        stored.put("users", java.util.Arrays.asList(Main.obj("id", "u1")));
        repository.save(stored);
        Map<String, Object> loaded = repository.load();
        check("SQLite repository saves and reloads data", loaded.get("users") instanceof List
                && ((List<?>) loaded.get("users")).size() == 1);
        DocumentRepository jsonRepository = new JsonDocumentRepository(directory.resolve("clinic.json"));
        jsonRepository.save(stored);
        check("JSON repository implementation remains replaceable",
                jsonRepository.load().get("users") instanceof List
                        && ((List<?>) jsonRepository.load().get("users")).size() == 1);

        System.out.println("\nSHOULD test summary: " + passed + " passed, " + failed + " failed.");
        if (failed > 0) System.exit(1);
    }
}
