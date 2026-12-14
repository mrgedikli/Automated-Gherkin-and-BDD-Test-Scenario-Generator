package edu.gtu.cse443.gherkingen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** FR-39 to FR-41: the error report is displayed and, on request, saved. */
class ErrorReportCliTest {
    @TempDir
    Path temp;

    @Test
    void theSavedReportIsTheDisplayedReport() throws IOException {
        Path report = temp.resolve("reports/errors.txt");
        CliRun run = CliRun.generate("samples/payment.txt", "--report", report, "-o", temp);
        assertEquals(1, run.exit(), run.err());
        String saved = Files.readString(report);
        assertTrue(saved.startsWith("ERROR REPORT\nLine 4 REQ-4 INPUT ERROR: missing response clause\n"), saved);
        assertTrue(saved.contains("Line 9 REQ-2 INPUT ERROR: duplicate requirement ID"), saved);
        assertTrue(run.out().contains(saved));
        assertTrue(run.out().contains("Report saved to " + report));
    }

    @Test
    void aPreviewWritesNoReportFile() throws IOException {
        Path report = temp.resolve("errors.txt");
        CliRun run = CliRun.generate("samples/payment.txt", "--preview-only", "--report", report);
        assertEquals(1, run.exit(), run.err());
        assertFalse(Files.exists(report));
        assertTrue(run.out().contains("ERROR REPORT"), run.out());
        assertTrue(run.out().contains("the error report was not saved"), run.out());
    }

    @Test
    void anExistingFileIsNotReplacedWithoutConfirmation() throws IOException {
        Path existing = Files.writeString(temp.resolve("old.feature"), "Feature: keep me\n");
        CliRun run = CliRun.generate("samples/payment.txt", "--report", existing, "-o", temp.resolve("out"));
        assertEquals(1, run.exit(), run.err());
        assertEquals("Feature: keep me\n", Files.readString(existing));
        assertTrue(run.out().contains("Skipped: " + existing), run.out());
    }

    @Test
    void theReportCannotTakeTheNameOfAnOutputFile() throws IOException {
        Path input = Files.writeString(temp.resolve("shop.txt"),
                "When the user pays, the system shall print a receipt.\nWhen x, broken.\n");
        for (String name : new String[] {"shop.feature", "./SHOP.feature"}) {
            Path directory = Files.createTempDirectory(temp, "out");
            CliRun run = CliRun.generate(input, "--report", directory.resolve(name), "-o", directory);
            assertEquals(2, run.exit(), run.out());
            assertTrue(run.err().contains("is also an output file"), run.err());
            assertTrue(Files.readString(directory.resolve("shop.feature")).startsWith("Feature:"));
        }
    }

    @Test
    void noReportIsWrittenWhenThereIsNothingToReport() {
        Path report = temp.resolve("errors.txt");
        CliRun run = CliRun.generate("samples/login.txt", "--preview-only", "--report", report);
        assertEquals(0, run.exit(), run.err());
        assertFalse(Files.exists(report));
        assertTrue(run.out().contains("no error report was written"));
    }

    @Test
    void theRequirementsFileIsNeverOverwritten() throws IOException {
        Path input = Files.writeString(temp.resolve("bad.txt"), "When x, broken.\n");
        CliRun run = CliRun.generate(input, "--report", temp.resolve("./bad.txt"), "-o", temp);
        assertEquals(2, run.exit());
        assertTrue(run.err().contains("INPUT ERROR"));
        assertEquals("When x, broken.\n", Files.readString(input));
    }

    @Test
    void aReportThatCannotBeWrittenIsReportedAndTheFeaturesAreStillExported() throws IOException {
        Path folder = Files.createDirectory(temp.resolve("taken"));
        Files.writeString(folder.resolve("x"), "keeps the folder non-empty");
        CliRun run = CliRun.generate("samples/payment.txt", "--report", folder, "-o", temp.resolve("out"));
        assertEquals(2, run.exit());
        assertTrue(run.err().contains("INPUT ERROR: cannot write"), run.err());
        try (var files = Files.list(temp.resolve("out"))) {
            assertTrue(files.findAny().isPresent());
        }
    }
}
