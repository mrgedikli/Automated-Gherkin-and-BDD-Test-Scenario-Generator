package edu.gtu.cse443.gherkingen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** FR-51 and FR-52: Gherkin, Markdown and JSON output. */
class OutputFormatCliTest {
    @TempDir
    Path temp;

    private Path requirements(String text) throws IOException {
        return Files.writeString(temp.resolve("pay.txt"), text);
    }

    @Test
    void gherkinIsTheDefaultFormat() throws IOException {
        Path input = requirements("When the user pays, the system shall charge the card.\n");
        CliRun run = CliRun.generate(input, "-o", temp.resolve("out"));
        assertEquals(0, run.exit(), run.err());
        assertTrue(Files.exists(temp.resolve("out/pay.feature")));
    }

    @Test
    void markdownFileEscapesMarkupAndThePreviewStaysGherkin() throws IOException {
        Path input = requirements("When the user types <b>*hi*</b>, the system shall show user_name.\n");
        CliRun run = CliRun.generate(input, "--out", "Markdown", "-o", temp.resolve("out"));
        assertEquals(0, run.exit(), run.err());
        String markdown = Files.readString(temp.resolve("out/pay.md"));
        assertEquals("""
                # Feature: pay

                ## Scenario: The user types \\<b\\>\\*hi\\*\\</b\\>

                Tags: `@L1` `@positive`

                - **When** the user types \\<b\\>\\*hi\\*\\</b\\>
                - **Then** the system shows user\\_name
                """, markdown);
        assertTrue(run.out().contains("  Scenario: The user types <b>*hi*</b>"));
        assertFalse(Files.exists(temp.resolve("out/pay.feature")));
    }

    @Test
    void jsonFollowsTheDocumentedStructure() throws IOException {
        Path input = requirements("""
                REQ-7: While the account is active, when the user pays, the system shall charge the card.
                REQ-8: While the account is active, when the user says "no", the system shall stop.
                """);
        CliRun run = CliRun.generate(input, "--out", "json", "-o", temp);
        assertEquals(0, run.exit(), run.err());
        String text = Files.readString(temp.resolve("pay.json"));
        assertFalse(text.contains("\r"), "line ends must not depend on the operating system");
        JsonNode json = new ObjectMapper().readTree(text);
        assertEquals("pay", json.get("feature").asText());
        assertEquals("", json.get("description").asText());
        assertEquals("the account is active", json.at("/background/0/text").asText());
        assertEquals("Given", json.at("/background/0/keyword").asText());
        assertEquals("positive", json.at("/scenarios/0/kind").asText());
        assertEquals("REQ-7", json.at("/scenarios/0/requirementId").asText());
        assertEquals("@REQ-7", json.at("/scenarios/0/tags/0").asText());
        assertEquals("When", json.at("/scenarios/0/steps/0/keyword").asText());
        assertEquals("the user says \"no\"", json.at("/scenarios/1/steps/0/text").asText());
        assertEquals(2, json.get("scenarios").size());
    }

    @Test
    void userStoriesBecomeOneFilePerStory() throws IOException {
        CliRun run = CliRun.generate("samples/cart.txt", "--in", "story", "--out", "markdown", "-o", temp);
        assertEquals(0, run.exit(), run.err());
        try (var files = Files.list(temp)) {
            assertEquals(3, files.filter(file -> file.toString().endsWith(".md")).count());
        }
    }

    @Test
    void unknownFormatIsAnInputError() throws IOException {
        CliRun run = CliRun.generate(requirements("The system shall run.\n"), "--out", "xml", "-o", temp);
        assertEquals(2, run.exit());
        assertTrue(run.err().contains("INPUT ERROR"));
        assertTrue(run.err().contains("gherkin|markdown|json"));
    }

    @Test
    void theJsonSchemaIsDeliveredInTheJar() throws IOException {
        try (InputStream schema = getClass().getResourceAsStream("/gherkingen-output.schema.json")) {
            assertEquals("object", new ObjectMapper().readTree(schema).get("type").asText());
        }
    }
}
