import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.LinkedHashMap;
import java.util.Map;

public class SQLiteDocumentRepository implements DocumentRepository {
    private final Path databasePath;

    public SQLiteDocumentRepository(Path databasePath) {
        this.databasePath = databasePath.toAbsolutePath().normalize();
    }

    private Connection connection() throws Exception {
        Files.createDirectories(databasePath.getParent());
        return DriverManager.getConnection("jdbc:sqlite:" + databasePath);
    }

    @Override
    public Map<String, Object> load() {
        try (Connection connection = connection(); Statement statement = connection.createStatement()) {
            statement.executeUpdate("CREATE TABLE IF NOT EXISTS clinic_document (id TEXT PRIMARY KEY, json TEXT NOT NULL)");
            try (PreparedStatement select = connection.prepareStatement(
                    "SELECT json FROM clinic_document WHERE id = 'main'");
                 ResultSet result = select.executeQuery()) {
                if (result.next()) {
                    Object parsed = Main.Json.parse(result.getString("json"));
                    return parsed instanceof Map ? Main.map(parsed) : new LinkedHashMap<>();
                }
            }
            return new LinkedHashMap<>();
        } catch (Exception exception) {
            throw new IllegalStateException("Could not load SQLite data", exception);
        }
    }

    @Override
    public void save(Map<String, Object> document) {
        try (Connection connection = connection(); Statement statement = connection.createStatement()) {
            statement.executeUpdate("CREATE TABLE IF NOT EXISTS clinic_document (id TEXT PRIMARY KEY, json TEXT NOT NULL)");
            try (PreparedStatement upsert = connection.prepareStatement(
                    "INSERT INTO clinic_document(id, json) VALUES('main', ?) "
                    + "ON CONFLICT(id) DO UPDATE SET json = excluded.json")) {
                upsert.setString(1, Main.Json.stringify(document));
                upsert.executeUpdate();
            }
        } catch (Exception exception) {
            throw new IllegalStateException("Could not save SQLite data", exception);
        }
    }
}
