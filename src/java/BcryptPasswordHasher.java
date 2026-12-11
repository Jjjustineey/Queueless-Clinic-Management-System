import org.mindrot.jbcrypt.BCrypt;

public class BcryptPasswordHasher implements PasswordHasher {
    private final int logRounds;

    public BcryptPasswordHasher() {
        this(12);
    }

    public BcryptPasswordHasher(int logRounds) {
        this.logRounds = logRounds;
    }

    @Override
    public String hash(String password) {
        return "bcrypt$" + BCrypt.hashpw(password, BCrypt.gensalt(logRounds));
    }

    @Override
    public boolean verify(String password, String encodedHash) {
        try {
            String bcryptHash = encodedHash.startsWith("bcrypt$")
                    ? encodedHash.substring("bcrypt$".length())
                    : encodedHash;
            return BCrypt.checkpw(password, bcryptHash);
        } catch (Exception exception) {
            return false;
        }
    }
}
