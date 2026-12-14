package edu.gtu.cse443.gherkingen;

import edu.gtu.cse443.gherkingen.cli.CommandLineInterface;
import io.cucumber.gherkin.GherkinParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NegativeScenarioCliTest {
    @TempDir Path temp;
    private final StringWriter output = new StringWriter();
    private final StringWriter errors = new StringWriter();

    @Test
    void securityAddsOneNegativeScenarioPerEligibleRequirement() throws Exception {
        assertEquals(0, run("generate", "samples/security.txt", "--negative", "-o", temp.toString()));
        Path path = temp.resolve("account_security.feature");
        String content = Files.readString(path);
        assertTrue(content.contains("""
                  Background:
                    Given the account is active
                """));
        assertTrue(content.contains("""
                  @REQ-7 @negative
                  Scenario: The user enters a wrong password - negative
                    When the condition "the user enters a wrong password" is not met
                    Then the system does not display an error message
                """));
        assertTrue(content.contains("""
                  @REQ-9 @negative
                  Scenario: The user enters a wrong password three times - negative
                    When the condition "the user enters a wrong password three times" is not met
                    Then the system does not lock the account
                """));
        var messages = GherkinParser.builder().includePickles(true).build().parse(path).toList();
        assertTrue(messages.stream().noneMatch(message -> message.getParseError().isPresent()));
        assertEquals(4, messages.stream().filter(message -> message.getPickle().isPresent()).count());
        assertTrue(output.toString().contains("positive: 2 | negative: 2"));
        assertEquals("", errors.toString());
    }

    @Test
    void negativeGenerationIsDisabledByDefault() {
        assertEquals(0, run("generate", "samples/security.txt", "--preview-only"));
        assertTrue(output.toString().contains("0 normalized | 2 scenarios"));
        assertFalse(output.toString().contains("@negative"));
    }

    @Test
    void onlyEligiblePatternsAreNegatedAndInvalidRowsAreReported() throws Exception {
        Path input = Files.writeString(temp.resolve("mix.txt"), """
                OPT: Where alerts are enabled, the client shall be ready.
                COMBO: While signed in, when a user submits a request, when the queue is open, the gateway shall not log a warning.
                STATE: While signed in, the system shall show the menu.
                ALWAYS: The system shall keep time.
                STORY: As a user, I want to see the menu.
                BROKEN: When the user waits, the system fails.
                """);
        assertEquals(1, run("generate", input.toString(), "--negative", "--preview-only"));
        String content = output.toString();
        assertTrue(content.contains("@OPT @negative"));
        assertTrue(content.contains("Given the condition \"alerts are enabled\" is not met"));
        assertTrue(content.contains("Then the client is not ready"));
        assertTrue(content.contains("@COMBO @negative"));
        assertTrue(content.contains("Given signed in"));
        assertTrue(content.contains("When at least one of the conditions \"a user submits a request\" "
                + "and \"the queue is open\" is not met"));
        assertTrue(content.contains("Then the gateway logs a warning"));
        assertFalse(content.contains("@STATE @negative"));
        assertFalse(content.contains("@ALWAYS @negative"));
        assertFalse(content.contains("@STORY @negative"));
        assertFalse(content.contains("@BROKEN "));
        assertTrue(content.contains("Line 6 BROKEN INPUT ERROR: missing response clause"));
        assertTrue(content.contains("positive: 5 | negative: 2"));
    }

    private int run(String... args) {
        return CommandLineInterface.run(args, new PrintWriter(output, true), new PrintWriter(errors, true));
    }
}
