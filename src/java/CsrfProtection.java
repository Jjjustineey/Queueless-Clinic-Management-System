import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class CsrfProtection {
    private final Map<String, String> tokens = new ConcurrentHashMap<>();

    public String createToken(String sessionToken) {
        if (sessionToken == null || sessionToken.isBlank()) return null;
        String token = UUID.randomUUID().toString();
        tokens.put(sessionToken, token);
        return token;
    }

    public boolean isValid(String sessionToken, String suppliedToken) {
        return sessionToken != null && suppliedToken != null
                && suppliedToken.equals(tokens.get(sessionToken));
    }

    public void invalidate(String sessionToken) {
        if (sessionToken != null) tokens.remove(sessionToken);
    }
}
