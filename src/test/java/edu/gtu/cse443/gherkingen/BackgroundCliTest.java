package edu.gtu.cse443.gherkingen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.cucumber.gherkin.GherkinParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** FR-30: Given steps shared by all scenarios of a feature move into a Background. */
class BackgroundCliTest {
    @TempDir
    Path temp;

    private String feature(String requirements) throws IOException {
        Path input = Files.writeString(temp.resolve("account.txt"), requirements);
        CliRun run = CliRun.generate(input, "-o", temp);
        assertEquals(0, run.exit(), run.out() + run.err());
        Path output = temp.resolve("account.feature");
        var messages = GherkinParser.builder().build().parse(output).toList();
        assertTrue(messages.stream().noneMatch(message -> message.getParseError().isPresent()));
        return Files.readString(output);
    }

    @Test
    void sharedGivenStepsAreWrittenOnce() throws IOException {
        String feature = feature("""
                A: While the user is logged in, when the user taps Save, the system shall save the form.
                B: While the user is logged in, when the user taps Delete, the system shall delete the form.
                """);
        assertTrue(feature.contains("""
                  Background:
                    Given the user is logged in

                  @A @positive
                  Scenario: The user taps Save
                    When the user taps Save
                """), feature);
        assertEquals(1, feature.split("Given ", -1).length - 1);
    }

    @Test
    void onlyTheSharedLeadingStepsMove() throws IOException {
        String feature = feature("""
                A: While logged in, while online, when the user syncs, the system shall upload.
                B: While logged in, when the user quits, the system shall close.
                """);
        assertTrue(feature.contains("  Background:\n    Given logged in\n\n"), feature);
        assertTrue(feature.contains("  Scenario: The user syncs\n    Given online\n    When the user syncs\n"), feature);
    }

    @Test
    void nothingMovesWhenOneScenarioHasNoSuchStep() throws IOException {
        String feature = feature("""
                A: While logged in, when the user syncs, the system shall upload.
                B: When the user quits, the system shall close.
                """);
        assertFalse(feature.contains("Background:"), feature);
    }

    @Test
    void aSingleScenarioKeepsItsGivenStep() throws IOException {
        String feature = feature("While logged in, the system shall show the menu.\n");
        assertFalse(feature.contains("Background:"), feature);
    }

    @Test
    void theSummaryNamesTheBackground() {
        CliRun run = CliRun.generate("samples/security.txt", "--negative", "--preview-only");
        assertTrue(run.out().contains("Background created for feature \"Account security\" (1 step)"), run.out());
    }
}
