import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

public class JsonDocumentRepository implements DocumentRepository {
    private final Path path;

    public JsonDocumentRepository(Path path) {
        this.path = path.toAbsolutePath().normalize();
    }

    @Override
    public Map<String, Object> load() {
        try {
            if (!Files.exists(path)) return new LinkedHashMap<>();
            Object parsed = Main.Json.parse(Files.readString(path, StandardCharsets.UTF_8));
            return parsed instanceof Map ? Main.map(parsed) : new LinkedHashMap<>();
        } catch (Exception exception) {
            throw new IllegalStateException("Could not load JSON data", exception);
        }
    }

    @Override
    public void save(Map<String, Object> document) {
        try {
            Files.createDirectories(path.getParent());
            Path temporary = path.resolveSibling(path.getFileName() + ".tmp");
            Files.writeString(temporary, Main.Json.stringify(document), StandardCharsets.UTF_8);
            Files.move(temporary, path,
                    java.nio.file.StandardCopyOption.ATOMIC_MOVE,
                    java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        } catch (java.nio.file.AtomicMoveNotSupportedException exception) {
            throw new IllegalStateException("Could not atomically save JSON data", exception);
        } catch (Exception exception) {
            throw new IllegalStateException("Could not save JSON data", exception);
        }
    }
}
