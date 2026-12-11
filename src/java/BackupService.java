import java.nio.file.Path;

public interface BackupService {
    Path createBackup();
    boolean verify(Path backup);
}
