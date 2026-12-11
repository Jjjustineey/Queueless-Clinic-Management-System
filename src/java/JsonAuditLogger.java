import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class JsonAuditLogger implements AuditLogger {
    private final Map<String, Object> document;
    private final int limit;

    public JsonAuditLogger(Map<String, Object> document) {
        this(document, 100);
    }

    public JsonAuditLogger(Map<String, Object> document, int limit) {
        this.document = document;
        this.limit = limit;
    }

    @Override
    public void record(String actor, String action, String affectedRecord) {
        Object current = document.get("auditLog");
        List<Object> entries = current instanceof List ? (List<Object>) current : new ArrayList<>();
        Map<String, Object> entry = new java.util.LinkedHashMap<>();
        entry.put("actor", actor == null ? "SYSTEM" : actor);
        entry.put("action", action);
        entry.put("affectedRecord", affectedRecord);
        entry.put("time", Instant.now().toString());
        entries.add(0, entry);
        while (entries.size() > limit) entries.remove(entries.size() - 1);
        document.put("auditLog", entries);
    }
}
