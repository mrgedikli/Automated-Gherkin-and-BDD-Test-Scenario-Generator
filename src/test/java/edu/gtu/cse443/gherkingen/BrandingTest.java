package edu.gtu.cse443.gherkingen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.gtu.cse443.gherkingen.cli.CommandLineInterface;
import edu.gtu.cse443.gherkingen.control.LlmSetup;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The welcome appears for a person at a terminal and nowhere else. */
class BrandingTest {
    @TempDir
    Path temp;

    private static String run(boolean welcome, String... arguments) {
        StringWriter out = new StringWriter();
        var context = new CommandLineInterface.Context(LlmSetup.system(), writer -> null, welcome);
        assertEquals(0, CommandLineInterface.run(arguments, new PrintWriter(out, true),
                new PrintWriter(new StringWriter(), true), context));
        return out.toString();
    }

    @Test
    void startingWithoutArgumentsWelcomesAndShowsHowToBegin() {
        String out = run(true);
        assertTrue(out.contains("Welcome to gherkingen"), out);
        assertTrue(out.contains("CURATORES"), out);
        assertTrue(out.contains("Quick start:"), out);
    }

    @Test
    void helpAndGenerateGreetAPersonOnly() {
        assertTrue(run(true, "--help").contains("Welcome to gherkingen"));
        assertTrue(run(true, "generate", "samples/login.txt", "--preview-only").contains("CURATORES"));
        assertTrue(!run(false, "--help").contains("Welcome"));
        assertTrue(!run(false, "generate", "samples/login.txt", "--preview-only").contains("CURATORES"));
    }

    @Test
    void theBannerIsPlainAscii() {
        assertTrue(run(true).chars().allMatch(c -> c < 127));
    }
}
