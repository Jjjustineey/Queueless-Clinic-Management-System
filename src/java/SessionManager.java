public interface SessionManager {
    String create(String userId);
    String userId(String token);
    void invalidate(String token);
    boolean isExpired(String token);
}
