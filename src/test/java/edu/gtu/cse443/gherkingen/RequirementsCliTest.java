package edu.gtu.cse443.gherkingen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** End-to-end checks of single RAD requirements: help, logging, samples and load. */
class RequirementsCliTest {
    @TempDir
    Path temp;

    @Test
    void helpListsEveryCommandAndOption() {
        StringWriter out = new StringWriter();
        int exit = edu.gtu.cse443.gherkingen.cli.CommandLineInterface.run(new String[] {"--help"},
                new PrintWriter(out, true), new PrintWriter(new StringWriter(), true));
        assertEquals(0, exit);
        for (String word : List.of("generate", "gui", "--in", "--out", "--output-dir", "--negative", "--boundary",
                "--llm", "--report", "--preview-only", "--verbose", "--help", "features")) {
            assertTrue(out.toString().contains(word), word + " is missing:\n" + out);
        }
    }

    @Test
    void verboseLogsEachStep() {
        CliRun run = CliRun.generate("samples/login.txt", "--verbose", "-o", temp);
        assertEquals(0, run.exit(), run.err());
        for (String step : List.of("[verbose] reading", "[verbose] validating 6 requirements",
                "[verbose] generating scenarios", "[verbose] writing")) {
            assertTrue(run.out().contains(step), run.out());
        }
    }

    @Test
    void everySampleWorksInEveryFormat() {
        for (String sample : List.of("login", "cart", "security", "payment", "notes")) {
            for (String format : List.of("gherkin", "markdown", "json")) {
                CliRun run = CliRun.generate("samples/" + sample + ".txt", "--out", format, "--negative",
                        "--boundary", "-o", temp.resolve(sample + format));
                int expected = sample.equals("payment") || sample.equals("notes") ? 1 : 0;
                assertEquals(expected, run.exit(), sample + " " + format + run.out() + run.err());
            }
        }
    }

    private Path large(int size) throws IOException {
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < size; i++) {
            text.append("Feature: F").append(i / 20).append('\n').append("R").append(i)
                    .append(": While logged in, when the user taps button ").append(i)
                    .append(" at least 3 times, the system shall show page ").append(i).append(".\n");
        }
        return Files.writeString(temp.resolve("large" + size + ".txt"), text);
    }

    /** NFR-10 and NFR-12. The build limits the test JVM to 512 MB. */
    @Test
    void largeFilesAreProcessedInTime() throws IOException {
        Path medium = large(500);
        long start = System.nanoTime();
        assertEquals(0, CliRun.generate(medium, "-o", temp.resolve("medium")).exit());
        assertTrue(Duration.ofNanos(System.nanoTime() - start).compareTo(Duration.ofSeconds(5)) < 0);
        CliRun huge = CliRun.generate(large(10_000), "--negative", "--boundary", "-o", temp.resolve("huge"));
        assertEquals(0, huge.exit(), huge.err());
        assertTrue(huge.out().contains("10000 read | 10000 valid"));
    }

    @Test
    void identicalRunsGiveIdenticalFiles() throws IOException {
        for (String format : List.of("gherkin", "markdown", "json")) {
            CliRun.generate("samples/security.txt", "--negative", "--boundary", "--out", format, "-o",
                    temp.resolve("a" + format));
            CliRun.generate("samples/security.txt", "--negative", "--boundary", "--out", format, "-o",
                    temp.resolve("b" + format));
            try (var files = Files.list(temp.resolve("a" + format))) {
                for (Path file : files.toList()) {
                    assertEquals(-1, Files.mismatch(file, temp.resolve("b" + format).resolve(file.getFileName())));
                }
            }
        }
    }
}
