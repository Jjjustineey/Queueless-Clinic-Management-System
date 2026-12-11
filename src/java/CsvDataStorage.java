import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class CsvDataStorage {
    private static final String PATIENTS_FILE = "patients.csv";
    private static final String APPOINTMENTS_FILE = "appointments.csv";
    private static final String QUEUES_FILE = "queues.csv";

    private static final List<String> PATIENT_COLUMNS = Arrays.asList(
            "id", "fullName", "mobile", "email", "age", "sex", "category");
    private static final List<String> APPOINTMENT_COLUMNS = Arrays.asList(
            "id", "patientId", "service", "date", "time", "priority",
            "doctor", "createdAt", "walkIn", "reassignedFrom",
            "reassignedTo", "cancelledAt");
    private static final List<String> QUEUE_COLUMNS = Arrays.asList(
            "appointmentId", "patientId", "queueNumber", "status",
            "estimatedWaitMinutes");
    private static final Set<String> APPOINTMENT_STATUSES = Set.of(
            "Waiting", "Checking", "Completed", "No-Show", "Cancelled",
            "Re-Assigned");

    private final Path directory;
    private final Set<String> protectedFiles = new HashSet<>();
    private final Set<String> reportedProtectedFiles = new HashSet<>();

    public CsvDataStorage(Path directory) {
        this.directory = directory.toAbsolutePath().normalize();
    }

    public int loadInto(Map<String, Object> document) {
        List<Object> patients = collection(document, "patientRecords");
        List<Object> appointments = collection(document, "appointments");
        List<Object> users = collection(document, "users");

        List<String> missingFiles = new ArrayList<>();
        for (String filename : Arrays.asList(PATIENTS_FILE, APPOINTMENTS_FILE, QUEUES_FILE)) {
            if (!Files.exists(directory.resolve(filename))) missingFiles.add(filename);
        }
        if (missingFiles.size() == 3) {
            System.out.println("No saved CSV data found in " + directory
                    + "; SQLite records will be used.");
        } else if (!missingFiles.isEmpty()) {
            System.out.println("CSV data notice: missing file(s) " + missingFiles
                    + " in " + directory + "; those record sets were treated as empty.");
        }

        List<Map<String, String>> patientRows = readTable(PATIENTS_FILE, PATIENT_COLUMNS);
        List<Map<String, String>> appointmentRows =
                readTable(APPOINTMENTS_FILE, APPOINTMENT_COLUMNS);
        List<Map<String, String>> queueRows = readTable(QUEUES_FILE, QUEUE_COLUMNS);

        Map<String, Map<String, String>> patientsById =
                indexRows(patientRows, "id", PATIENTS_FILE);
        Map<String, Map<String, String>> appointmentsById =
                indexRows(appointmentRows, "id", APPOINTMENTS_FILE);
        Map<String, Map<String, String>> queuesByAppointmentId =
                indexRows(queueRows, "appointmentId", QUEUES_FILE);

        int imported = 0;
        Map<String, Map<String, Object>> availablePatients = new LinkedHashMap<>();

        for (Object value : users) {
            Map<String, Object> user = asMap(value);
            if (isPatientAccount(user)) {
                availablePatients.put(text(user.get("id")), profileFromAccount(user));
            }
        }
        for (Object value : patients) {
            Map<String, Object> patient = asMap(value);
            String id = text(patient.get("id"));
            if (!id.isBlank()) availablePatients.putIfAbsent(id, patient);
        }

        Set<String> existingPatientIds = new HashSet<>(availablePatients.keySet());
        for (Map.Entry<String, Map<String, String>> row : patientsById.entrySet()) {
            String id = row.getKey();
            Map<String, Object> profile = patientFromRow(row.getValue());
            if (profile == null) {
                protect(PATIENTS_FILE, "invalid patient record " + id);
                continue;
            }
            if (existingPatientIds.contains(id)) continue;
            patients.add(profile);
            availablePatients.put(id, profile);
            existingPatientIds.add(id);
            imported++;
        }

        Set<String> existingAppointmentIds = new HashSet<>();
        for (Object value : appointments) {
            String id = text(asMap(value).get("id"));
            if (!id.isBlank()) existingAppointmentIds.add(id);
        }

        for (Map.Entry<String, Map<String, String>> row : appointmentsById.entrySet()) {
            String id = row.getKey();
            Map<String, String> appointmentRow = row.getValue();
            Map<String, String> queueRow = queuesByAppointmentId.get(id);
            if (queueRow == null) {
                protect(APPOINTMENTS_FILE, "appointment " + id + " has no queue row");
                if (Files.exists(directory.resolve(QUEUES_FILE))) {
                    protect(QUEUES_FILE, "queue row for appointment " + id + " is missing");
                }
                continue;
            }
            if (!validQueueRow(queueRow)) {
                protect(QUEUES_FILE, "invalid queue record for appointment " + id);
                protect(APPOINTMENTS_FILE, "queue status for appointment " + id + " is invalid");
                continue;
            }
            Map<String, Object> appointment = appointmentFromRows(
                    appointmentRow, queueRow, availablePatients.get(appointmentRow.get("patientId")));
            if (appointment == null) {
                protect(APPOINTMENTS_FILE, "invalid appointment or relationship " + id);
                protect(QUEUES_FILE, "queue relationship for appointment " + id + " is invalid");
                continue;
            }
            if (existingAppointmentIds.contains(id)) continue;
            appointments.add(appointment);
            existingAppointmentIds.add(id);
            imported++;
        }

        for (String id : queuesByAppointmentId.keySet()) {
            if (!appointmentsById.containsKey(id) && !existingAppointmentIds.contains(id)) {
                protect(QUEUES_FILE, "queue row " + id + " has no appointment row");
            }
        }

        return imported;
    }

    public void save(Map<String, Object> document) {
        Map<String, Map<String, Object>> patientsById = new LinkedHashMap<>();
        for (Object value : collection(document, "users")) {
            Map<String, Object> user = asMap(value);
            if (isPatientAccount(user)) {
                addPatient(patientsById, profileFromAccount(user));
            }
        }
        for (Object value : collection(document, "patientRecords")) {
            addPatient(patientsById, asMap(value));
        }

        List<Object> appointments = collection(document, "appointments");
        for (Object value : appointments) {
            Map<String, Object> appointment = asMap(value);
            String patientId = text(appointment.get("patientId"));
            if (patientId.isBlank() || patientsById.containsKey(patientId)) continue;
            patientsById.put(patientId, profileFromAppointment(appointment));
        }

        List<List<String>> patientRows = new ArrayList<>();
        for (Map<String, Object> patient : patientsById.values()) {
            patientRows.add(Arrays.asList(
                    text(patient.get("id")),
                    text(patient.get("fullName")),
                    text(patient.get("mobile")),
                    text(patient.get("email")),
                    text(patient.get("age")),
                    text(patient.get("sex")),
                    text(patient.get("category"))));
        }

        List<List<String>> appointmentRows = new ArrayList<>();
        List<List<String>> queueRows = new ArrayList<>();
        for (Object value : appointments) {
            Map<String, Object> appointment = asMap(value);
            String id = text(appointment.get("id"));
            String patientId = text(appointment.get("patientId"));
            if (id.isBlank() || patientId.isBlank()
                    || !patientsById.containsKey(patientId)) {
                throw new CsvStorageException(
                        "Cannot export appointment without a valid ID and patient relationship.");
            }

            appointmentRows.add(Arrays.asList(
                    id,
                    patientId,
                    text(appointment.get("service")),
                    text(appointment.get("date")),
                    text(appointment.get("time")),
                    text(appointment.get("priority")),
                    text(appointment.get("doctor")),
                    text(appointment.get("createdAt")),
                    booleanText(appointment.get("walkIn")),
                    text(appointment.get("reassignedFrom")),
                    text(appointment.get("reassignedTo")),
                    text(appointment.get("cancelledAt"))));

            int queueNumber = integer(appointment.get("queue"), -1);
            String status = text(appointment.get("status"));
            if (queueNumber <= 0 || !APPOINTMENT_STATUSES.contains(status)) {
                throw new CsvStorageException(
                        "Cannot export appointment with an invalid queue number or status: " + id);
            }
            queueRows.add(Arrays.asList(
                    id,
                    patientId,
                    Integer.toString(queueNumber),
                    status,
                    text(appointment.get("estimatedWaitMinutes"))));
        }

        writeTable(PATIENTS_FILE, PATIENT_COLUMNS, patientRows);
        writeTable(APPOINTMENTS_FILE, APPOINTMENT_COLUMNS, appointmentRows);
        writeTable(QUEUES_FILE, QUEUE_COLUMNS, queueRows);
    }

    private List<Map<String, String>> readTable(String filename, List<String> columns) {
        Path file = directory.resolve(filename);
        if (!Files.exists(file)) return Collections.emptyList();

        try {
            String content = Files.readString(file, StandardCharsets.UTF_8);
            if (content.isEmpty()) {
                System.err.println("CSV data notice: " + file
                        + " is empty; it will be treated as an empty record set.");
                return Collections.emptyList();
            }

            List<List<String>> rows;
            try {
                rows = parseCsv(content);
            } catch (CsvParseException exception) {
                protect(filename, exception.getMessage());
                rows = exception.recoverableRows;
            }
            if (rows.isEmpty() || !new LinkedHashSet<>(rows.get(0)).equals(
                    new LinkedHashSet<>(columns))) {
                protect(filename, "unexpected or missing CSV header");
                return Collections.emptyList();
            }

            Map<String, Integer> columnIndexes = new HashMap<>();
            for (int index = 0; index < rows.get(0).size(); index++) {
                columnIndexes.put(rows.get(0).get(index), index);
            }
            List<Map<String, String>> records = new ArrayList<>();
            for (int rowIndex = 1; rowIndex < rows.size(); rowIndex++) {
                List<String> values = rows.get(rowIndex);
                if (values.size() == 1 && values.get(0).isEmpty()) continue;
                if (values.size() != rows.get(0).size()) {
                    protect(filename, "row " + (rowIndex + 1) + " has an invalid number of fields");
                    continue;
                }

                Map<String, String> record = new LinkedHashMap<>();
                for (String column : columns) {
                    record.put(column, values.get(columnIndexes.get(column)));
                }
                records.add(record);
            }
            return records;
        } catch (IOException | IllegalArgumentException exception) {
            protect(filename, exception.getMessage());
            return Collections.emptyList();
        }
    }

    private Map<String, Map<String, String>> indexRows(
            List<Map<String, String>> rows, String idColumn, String filename) {
        Map<String, Map<String, String>> indexed = new LinkedHashMap<>();
        for (Map<String, String> row : rows) {
            String id = row.get(idColumn) == null ? "" : row.get(idColumn).trim();
            if (id.isBlank()) {
                protect(filename, "record is missing " + idColumn);
                continue;
            }
            if (indexed.putIfAbsent(id, row) != null) {
                protect(filename, "duplicate " + idColumn + " " + id);
            }
        }
        return indexed;
    }

    private static Map<String, Object> patientFromRow(Map<String, String> row) {
        String id = row.get("id").trim();
        String fullName = row.get("fullName").trim();
        if (id.isBlank() || fullName.isBlank()) return null;
        String rawAge = row.get("age").trim();
        if (!rawAge.isEmpty()) {
            int age = parseInteger(rawAge, -1);
            if (age < 0 || age > 130) return null;
        }

        Map<String, Object> patient = new LinkedHashMap<>();
        patient.put("id", id);
        patient.put("fullName", fullName);
        putIfPresent(patient, "mobile", row.get("mobile"));
        putIfPresent(patient, "email", row.get("email"));
        putIfPresent(patient, "age", row.get("age"));
        putIfPresent(patient, "sex", row.get("sex"));
        putIfPresent(patient, "category", row.get("category"));
        return patient;
    }

    private static Map<String, Object> appointmentFromRows(
            Map<String, String> appointmentRow,
            Map<String, String> queueRow,
            Map<String, Object> patient) {
        String id = appointmentRow.get("id").trim();
        String patientId = appointmentRow.get("patientId").trim();
        String service = appointmentRow.get("service").trim();
        String date = appointmentRow.get("date").trim();
        String time = appointmentRow.get("time").trim();
        String queuePatientId = queueRow.get("patientId").trim();
        String status = queueRow.get("status").trim();
        int queueNumber = parseInteger(queueRow.get("queueNumber"), -1);
        int priority = parseInteger(appointmentRow.get("priority"), -1);
        String walkIn = appointmentRow.get("walkIn").trim();

        if (id.isBlank() || patientId.isBlank() || service.isBlank()
                || !patientId.equals(queuePatientId) || patient == null
                || !id.equals(queueRow.get("appointmentId").trim())
                || queueNumber <= 0 || priority < 0 || !APPOINTMENT_STATUSES.contains(status)
                || !(walkIn.equalsIgnoreCase("true") || walkIn.equalsIgnoreCase("false"))) {
            return null;
        }
        try {
            LocalDate.parse(date);
            LocalTime.parse(time);
        } catch (RuntimeException exception) {
            return null;
        }

        Map<String, Object> appointment = new LinkedHashMap<>();
        appointment.put("id", id);
        appointment.put("patientId", patientId);
        appointment.put("patientName", patient.get("fullName"));
        appointment.put("category", patient.get("category"));
        appointment.put("age", patient.get("age"));
        appointment.put("sex", patient.get("sex"));
        appointment.put("mobile", patient.get("mobile"));
        appointment.put("email", patient.get("email"));
        appointment.put("service", service);
        appointment.put("date", date);
        appointment.put("time", time);
        appointment.put("priority", priority);
        appointment.put("queue", queueNumber);
        appointment.put("status", status);
        appointment.put("doctor", appointmentRow.get("doctor"));
        appointment.put("createdAt", appointmentRow.get("createdAt"));
        appointment.put("walkIn", Boolean.parseBoolean(walkIn));
        putIfPresent(appointment, "reassignedFrom", appointmentRow.get("reassignedFrom"));
        putIfPresent(appointment, "reassignedTo", appointmentRow.get("reassignedTo"));
        putIfPresent(appointment, "cancelledAt", appointmentRow.get("cancelledAt"));
        String rawWaitMinutes = queueRow.get("estimatedWaitMinutes").trim();
        if (!rawWaitMinutes.isEmpty()) {
            int waitMinutes = parseInteger(rawWaitMinutes, -1);
            if (waitMinutes < 0) return null;
            appointment.put("estimatedWaitMinutes", waitMinutes);
        }
        return appointment;
    }

    private static boolean validQueueRow(Map<String, String> row) {
        int queueNumber = parseInteger(row.get("queueNumber"), -1);
        String status = row.get("status").trim();
        String estimate = row.get("estimatedWaitMinutes").trim();
        return !row.get("appointmentId").trim().isBlank()
                && !row.get("patientId").trim().isBlank()
                && queueNumber > 0
                && APPOINTMENT_STATUSES.contains(status)
                && (estimate.isEmpty() || parseInteger(estimate, -1) >= 0);
    }

    private void writeTable(String filename, List<String> columns, List<List<String>> rows) {
        if (protectedFiles.contains(filename)) {
            if (reportedProtectedFiles.add(filename)) {
                System.err.println("CSV data warning: preserving damaged file "
                        + directory.resolve(filename)
                        + "; its contents were not overwritten.");
            }
            return;
        }

        Path temporary = directory.resolve(filename + ".tmp");
        try {
            Files.createDirectories(directory);
            StringBuilder output = new StringBuilder();
            appendCsvRow(output, columns);
            for (List<String> row : rows) appendCsvRow(output, row);

            Path target = directory.resolve(filename);
            Files.writeString(temporary, output.toString(), StandardCharsets.UTF_8);
            try {
                Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE,
                        StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException exception) {
                Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException exception) {
            try {
                Files.deleteIfExists(temporary);
            } catch (IOException cleanupException) {
                exception.addSuppressed(cleanupException);
            }
            throw new CsvStorageException("Could not save CSV data to "
                    + directory.resolve(filename), exception);
        }
    }

    private void protect(String filename, String reason) {
        protectedFiles.add(filename);
        System.err.println("CSV data warning: " + directory.resolve(filename)
                + " " + (reason == null ? "could not be read" : reason)
                + "; invalid records were skipped.");
    }

    private static List<List<String>> parseCsv(String content) {
        List<List<String>> rows = new ArrayList<>();
        List<String> row = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean quoted = false;
        boolean quoteClosed = false;

        for (int index = 0; index < content.length(); index++) {
            char current = content.charAt(index);
            if (quoted) {
                if (current == '"') {
                    if (index + 1 < content.length() && content.charAt(index + 1) == '"') {
                        field.append('"');
                        index++;
                    } else {
                        quoted = false;
                        quoteClosed = true;
                    }
                } else {
                    field.append(current);
                }
                continue;
            }

            if (quoteClosed && current != ',' && current != '\r' && current != '\n') {
                throw new CsvParseException("unexpected character after a quoted field", rows);
            }
            if (current == '"') {
                if (field.length() != 0 || quoteClosed) {
                    throw new CsvParseException("quote inside an unquoted field", rows);
                }
                quoted = true;
            } else if (current == ',') {
                row.add(field.toString());
                field.setLength(0);
                quoteClosed = false;
            } else if (current == '\r' || current == '\n') {
                row.add(field.toString());
                field.setLength(0);
                rows.add(row);
                row = new ArrayList<>();
                quoteClosed = false;
                if (current == '\r' && index + 1 < content.length()
                        && content.charAt(index + 1) == '\n') index++;
            } else {
                field.append(current);
            }
        }

        if (quoted) throw new CsvParseException("unterminated quoted field", rows);
        if (field.length() > 0 || !row.isEmpty() || quoteClosed) {
            row.add(field.toString());
            rows.add(row);
        }
        return rows;
    }

    private static void appendCsvRow(StringBuilder output, List<String> values) {
        for (int index = 0; index < values.size(); index++) {
            if (index > 0) output.append(',');
            String value = values.get(index) == null ? "" : values.get(index);
            output.append('"').append(value.replace("\"", "\"\"")).append('"');
        }
        output.append("\r\n");
    }

    private static void addPatient(
            Map<String, Map<String, Object>> patientsById, Map<String, Object> patient) {
        String id = text(patient.get("id"));
        if (!id.isBlank()) patientsById.putIfAbsent(id, patient);
    }

    private static Map<String, Object> profileFromAccount(Map<String, Object> user) {
        Map<String, Object> profile = new LinkedHashMap<>();
        profile.put("id", user.get("id"));
        profile.put("fullName", user.get("fullName"));
        copyIfPresent(profile, user, "mobile", "email", "age", "sex", "category");
        return profile;
    }

    private static Map<String, Object> profileFromAppointment(
            Map<String, Object> appointment) {
        Map<String, Object> profile = new LinkedHashMap<>();
        profile.put("id", appointment.get("patientId"));
        profile.put("fullName", appointment.get("patientName"));
        copyIfPresent(profile, appointment, "mobile", "email", "age", "sex", "category");
        return profile;
    }

    private static void copyIfPresent(
            Map<String, Object> target, Map<String, Object> source, String... keys) {
        for (String key : keys) {
            if (source.containsKey(key)) target.put(key, source.get(key));
        }
    }

    private static void putIfPresent(
            Map<String, Object> target, String key, String value) {
        if (value != null && !value.isBlank()) {
            if (key.equals("age")) {
                int age = parseInteger(value, -1);
                if (age >= 0 && age <= 130) target.put(key, age);
            } else {
                target.put(key, value);
            }
        }
    }

    private static boolean isPatientAccount(Map<String, Object> user) {
        return "patient".equalsIgnoreCase(text(user.get("role")));
    }

    private static List<Object> collection(Map<String, Object> document, String key) {
        Object current = document.get(key);
        if (current instanceof List<?>) return castList(current);
        List<Object> values = new ArrayList<>();
        document.put(key, values);
        return values;
    }

    private static Map<String, Object> asMap(Object value) {
        if (!(value instanceof Map<?, ?>)) return Collections.emptyMap();
        return castMap(value);
    }

    @SuppressWarnings("unchecked")
    private static List<Object> castList(Object value) {
        return (List<Object>) value;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> castMap(Object value) {
        return (Map<String, Object>) value;
    }

    private static String text(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    private static int integer(Object value, int fallback) {
        return value instanceof Number
                ? ((Number) value).intValue()
                : parseInteger(text(value), fallback);
    }

    private static int parseInteger(String value, int fallback) {
        try {
            return Integer.parseInt(value == null ? "" : value.trim());
        } catch (NumberFormatException exception) {
            return fallback;
        }
    }

    private static String booleanText(Object value) {
        return Boolean.TRUE.equals(value) ? "true" : "false";
    }

    private static final class CsvParseException extends IllegalArgumentException {
        private final List<List<String>> recoverableRows;

        private CsvParseException(String message, List<List<String>> recoverableRows) {
            super(message);
            this.recoverableRows = new ArrayList<>(recoverableRows);
        }
    }

    public static final class CsvStorageException extends RuntimeException {
        private CsvStorageException(String message) {
            super(message);
        }

        private CsvStorageException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
