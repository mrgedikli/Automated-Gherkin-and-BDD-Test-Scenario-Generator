package edu.gtu.cse443.gherkingen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** FR-10: a selected input format applies to every requirement of the file. */
class InputFormatCliTest {
    @TempDir
    Path temp;

    private CliRun run(String format) throws IOException {
        Path input = Files.writeString(temp.resolve("mixed.txt"), """
                E: When the user pays, the system shall print a receipt.
                S: As a buyer, I want to pay online so that I save time.
                """);
        return CliRun.generate(input, "--in", format, "--preview-only");
    }

    @Test
    void automaticDetectionAcceptsBoth() throws IOException {
        CliRun run = run("auto");
        assertEquals(0, run.exit(), run.out() + run.err());
        assertTrue(run.out().contains("2 read | 2 valid | 0 invalid"), run.out());
    }

    @Test
    void earsRejectsTheUserStory() throws IOException {
        CliRun run = run("ears");
        assertEquals(1, run.exit(), run.out());
        assertTrue(run.out().contains("Line 2 S INPUT ERROR"), run.out());
        assertTrue(run.out().contains("@E @positive"), run.out());
    }

    @Test
    void storyRejectsTheEarsSentence() throws IOException {
        CliRun run = run("story");
        assertEquals(1, run.exit(), run.out());
        assertTrue(run.out().contains("Line 1 E INPUT ERROR"), run.out());
        assertTrue(run.out().contains("@S"), run.out());
    }

    @Test
    void textTreatsEveryLineAsFreeText() throws IOException {
        CliRun run = run("text");
        assertEquals(1, run.exit(), run.out());
        assertTrue(run.out().contains("2 read | 0 valid | 2 invalid"), run.out());
    }
}
