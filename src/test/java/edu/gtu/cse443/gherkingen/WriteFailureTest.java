package edu.gtu.cse443.gherkingen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.gtu.cse443.gherkingen.output.SafeFileWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** FR-49 and NFR-8: a failed write changes nothing and leaves no partial or temporary file. */
class WriteFailureTest {
    @TempDir
    Path temp;

    private List<String> names(Path directory) throws IOException {
        try (var files = Files.list(directory)) {
            return files.map(file -> file.getFileName().toString()).sorted().toList();
        }
    }

    @Test
    void aFailureWhileWritingKeepsTheOldFile() throws IOException {
        Path target = Files.writeString(temp.resolve("a.feature"), "old");
        // Half a surrogate pair cannot be encoded, so the write fails after it has started.
        assertThrows(IOException.class, () -> new SafeFileWriter().write(target, "new \uD800"));
        assertEquals("old", Files.readString(target));
        assertEquals(List.of("a.feature"), names(temp));
    }

    @Test
    void theFilesWrittenBeforeAFailureStay() throws IOException {
        Path input = Files.writeString(temp.resolve("two.txt"), """
                Feature: First
                When the user pays, the system shall print a receipt.
                Feature: Second
                When the user leaves, the system shall end the session.
                """);
        Path out = temp.resolve("out");
        // A folder where the second file belongs makes that write fail.
        Files.createDirectories(out.resolve("second.feature/keep"));
        Files.writeString(out.resolve("second.feature/keep/x"), "x");
        CliRun run = CliRun.generate(input, "-o", out);
        assertEquals(2, run.exit(), run.out());
        assertTrue(run.err().contains("INPUT ERROR: cannot write " + out.resolve("second.feature")), run.err());
        assertTrue(run.out().contains("Written: " + out.resolve("first.feature")), run.out());
        assertTrue(Files.readString(out.resolve("first.feature")).startsWith("Feature: First"));
        assertEquals(List.of("first.feature", "second.feature"), names(out));
    }
}
