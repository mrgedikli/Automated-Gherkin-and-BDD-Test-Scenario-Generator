package edu.gtu.cse443.gherkingen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The traceability matrix: which requirement is covered by which scenarios. */
class TraceabilityCliTest {
    @TempDir
    Path temp;

    private Path requirements() throws IOException {
        return Files.writeString(temp.resolve("shop.txt"), """
                Feature: Shop
                REQ-1: When the user adds a product, the system shall show it in the cart.
                REQ-2: The system shall allow at most 20 items in the cart.
                REQ-3: Make the shop fast.
                REQ-4: When the user pays | now, the system shall send a receipt.
                """);
    }

    @Test
    void everyRequirementHasARowWithItsScenariosOrTheReason() throws IOException {
        Path matrix = temp.resolve("matrix.md");
        CliRun run = CliRun.generate(requirements(), "--negative", "--boundary", "-o", temp.resolve("out"),
                "--traceability", matrix);
        assertEquals(1, run.exit(), run.err());
        String text = Files.readString(matrix);
        assertTrue(text.startsWith("# Traceability matrix\n"), text);
        assertTrue(text.contains("| REQ-1 | 2 | When the user adds a product, the system shall show it in the cart. "
                + "| shop.feature | 1 | 1 | 0 | covered |"), text);
        assertTrue(text.contains("| REQ-2 | 3 |"), text);
        // The limit of 20 gives one Scenario Outline, which counts as one boundary scenario.
        assertTrue(text.contains("| shop.feature | 1 | 0 | 1 | covered |"), text);
        assertTrue(text.contains("| REQ-3 | 4 | Make the shop fast. |  | 0 | 0 | 0 | not covered:"), text);
        assertTrue(text.contains("pays \\| now"), "a pipe in the text must not break the table: " + text);
        assertTrue(text.endsWith("3 of 4 requirements are covered by scenarios.\n"), text);
    }

    @Test
    void theSameInputGivesTheSameMatrix() throws IOException {
        Path first = temp.resolve("a.md");
        Path second = temp.resolve("b.md");
        CliRun.generate(requirements(), "-o", temp.resolve("one"), "--traceability", first);
        CliRun.generate(requirements(), "-o", temp.resolve("two"), "--traceability", second);
        assertEquals(Files.readString(first), Files.readString(second));
    }

    @Test
    void aPreviewSavesNoMatrix() throws IOException {
        Path matrix = temp.resolve("matrix.md");
        CliRun run = CliRun.generate(requirements(), "--preview-only", "--traceability", matrix);
        assertTrue(run.out().contains("Preview only: the traceability matrix was not saved."), run.out());
        assertFalse(Files.exists(matrix));
    }

    @Test
    void anExistingFileIsKeptWithoutAYes() throws IOException {
        Path matrix = Files.writeString(temp.resolve("matrix.md"), "keep me\n");
        CliRun run = CliRun.generate(requirements(), "-o", temp.resolve("out"), "--traceability", matrix);
        assertTrue(run.out().contains("Skipped: " + matrix), run.out());
        assertEquals("keep me\n", Files.readString(matrix));
    }

    @Test
    void theMatrixCannotTakeTheNameOfAnotherFileOfTheRun() throws IOException {
        Path input = requirements();
        CliRun overInput = CliRun.generate(input, "-o", temp.resolve("out"), "--traceability", input);
        assertEquals(2, overInput.exit());
        assertTrue(overInput.err().contains("also another file of this run"), overInput.err());
        assertTrue(Files.readString(input).startsWith("Feature: Shop"));
        CliRun overFeature = CliRun.generate(input, "-o", temp.resolve("out"), "--traceability",
                temp.resolve("out/shop.feature"));
        assertEquals(2, overFeature.exit());
        CliRun overReport = CliRun.generate(input, "-o", temp.resolve("out"), "--report", temp.resolve("x.txt"),
                "--traceability", temp.resolve("x.txt"));
        assertEquals(2, overReport.exit());
    }
}
