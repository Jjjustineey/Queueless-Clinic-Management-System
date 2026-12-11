import java.security.SecureRandom;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class InMemoryResetCodeService implements ResetCodeService {
    private final SecureRandom random = new SecureRandom();
    private final long lifetimeSeconds;
    private final Map<String, Code> codes = new ConcurrentHashMap<>();

    private record Code(String code, Instant expiresAt) {}

    public InMemoryResetCodeService(long lifetimeSeconds) {
        this.lifetimeSeconds = lifetimeSeconds;
    }

    @Override
    public String create(String identity) {
        String code = String.format("%06d", random.nextInt(1000000));
        codes.put(identity, new Code(code, Instant.now().plusSeconds(lifetimeSeconds)));
        return code;
    }

    @Override
    public boolean verify(String identity, String code) {
        Code current = codes.get(identity);
        if (current == null || !current.expiresAt().isAfter(Instant.now())) {
            if (current != null) codes.remove(identity);
            return false;
        }
        return current.code().equals(code);
    }

    @Override
    public void invalidate(String identity) {
        if (identity != null) codes.remove(identity);
    }
}
