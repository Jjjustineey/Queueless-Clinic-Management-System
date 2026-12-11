import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.time.Instant;

public class DirectoryBackupService implements BackupService {
    private final Path source;
    private final Path backupDirectory;

    public DirectoryBackupService(Path source, Path backupDirectory) {
        this.source = source.toAbsolutePath().normalize();
        this.backupDirectory = backupDirectory.toAbsolutePath().normalize();
    }

    @Override
    public Path createBackup() {
        try {
            Files.createDirectories(backupDirectory);
            String timestamp = Instant.now().toString().replace(':', '-');
            Path backup = backupDirectory.resolve(source.getFileName() + "-" + timestamp + ".bak");
            if (!Files.isRegularFile(source)) {
                throw new IllegalStateException("Backup source is missing or not a file");
            }
            Files.copy(source, backup, StandardCopyOption.REPLACE_EXISTING);
            if (!verify(backup)) throw new IllegalStateException("Backup verification failed");
            return backup;
        } catch (Exception exception) {
            throw new IllegalStateException("Could not create backup", exception);
        }
    }

    @Override
    public boolean verify(Path backup) {
        try {
            if (backup == null || !backup.startsWith(backupDirectory)
                    || !Files.isRegularFile(source) || !Files.isRegularFile(backup)) return false;
            byte[] sourceHash = MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(source));
            byte[] backupHash = MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(backup));
            return MessageDigest.isEqual(sourceHash, backupHash);
        } catch (Exception exception) {
            return false;
        }
    }
}
