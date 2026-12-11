import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class InMemorySessionManager implements SessionManager {
    private final long lifetimeSeconds;
    private final Map<String, Session> sessions = new ConcurrentHashMap<>();

    private record Session(String userId, Instant expiresAt) {}

    public InMemorySessionManager(long lifetimeSeconds) {
        this.lifetimeSeconds = lifetimeSeconds;
    }

    @Override
    public synchronized String create(String userId) {
        String token = UUID.randomUUID().toString();
        sessions.put(token, new Session(userId, Instant.now().plusSeconds(lifetimeSeconds)));
        return token;
    }

    @Override
    public String userId(String token) {
        if (token == null || token.isBlank()) return null;
        Session session = sessions.get(token);
        if (session == null) return null;
        if (!session.expiresAt().isAfter(Instant.now())) {
            sessions.remove(token);
            return null;
        }
        return session.userId();
    }

    @Override
    public void invalidate(String token) {
        if (token != null) sessions.remove(token);
    }

    @Override
    public boolean isExpired(String token) {
        Session session = sessions.get(token);
        return session == null || session.expiresAt().isBefore(Instant.now());
    }
}
