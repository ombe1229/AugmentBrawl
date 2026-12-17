package moe.vespera.augmentbrawl;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;

final class LocalFiles {
    private LocalFiles() {}

    static void write(Path file, String contents) throws IOException {
        Files.createDirectories(file.getParent());
        Path tmp = Files.createTempFile(file.getParent(), ".brawl-", ".tmp");
        try {
            Files.writeString(tmp, contents, StandardCharsets.UTF_8);
            try {
                Files.move(
                        tmp,
                        file,
                        StandardCopyOption.ATOMIC_MOVE,
                        StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException ex) {
                Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(tmp);
        }
    }
}
