package edu.gtu.cse443.gherkingen.output;

import java.io.IOException;
import java.nio.file.*;

public final class SafeFileWriter {
    public void write(Path path, String content) throws IOException {
        // A bare file name such as "errors.txt" has no parent until it is made absolute.
        Path directory = path.toAbsolutePath().getParent();
        Files.createDirectories(directory);
        Path temporary = Files.createTempFile(directory, ".gherkingen-", ".tmp");
        // Runs on Ctrl+C as well; after the rename there is nothing left to delete.
        temporary.toFile().deleteOnExit();
        try {
            Files.writeString(temporary, content);
            Files.move(temporary, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }
}
