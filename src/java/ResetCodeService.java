public interface ResetCodeService {
    String create(String identity);
    boolean verify(String identity, String code);
    void invalidate(String identity);
}
