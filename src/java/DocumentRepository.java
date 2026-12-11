import java.util.Map;

public interface DocumentRepository {
    Map<String, Object> load();
    void save(Map<String, Object> document);
}
