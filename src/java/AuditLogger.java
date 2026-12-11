public interface AuditLogger {
    void record(String actor, String action, String affectedRecord);
}
