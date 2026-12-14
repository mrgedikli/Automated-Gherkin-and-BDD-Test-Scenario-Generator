package edu.gtu.cse443.gherkingen.output;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import edu.gtu.cse443.gherkingen.model.Clause;
import edu.gtu.cse443.gherkingen.model.ClauseKind;
import edu.gtu.cse443.gherkingen.model.EarsRequirement;
import edu.gtu.cse443.gherkingen.model.ExamplesTable;
import edu.gtu.cse443.gherkingen.model.Feature;
import edu.gtu.cse443.gherkingen.model.OutputFormat;
import edu.gtu.cse443.gherkingen.model.ScenarioBuilder;
import io.cucumber.gherkin.GherkinParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The formatters also write Scenario Outlines, although no strategy creates them yet (FR-29). */
class FormatterTest {
    private Feature outline() {
        var requirement = new EarsRequirement("R1", "The system shall lock.", 1, "Lock",
                List.of(new Clause(ClauseKind.SHALL, "lock")));
        var scenario = ScenarioBuilder.forRequirement(requirement).title("Attempts <count>")
                .when("the user fails <count> times").then("the system <outcome>")
                .examples(new ExamplesTable(List.of("count", "outcome"), List.of(List.of("3", "locks | waits"))))
                .build();
        return new Feature("Lock", "", List.of(scenario));
    }

    @Test
    void factoryReturnsTheFormatterOfTheFormat() {
        for (OutputFormat format : OutputFormat.values()) {
            assertEquals(format, new FormatterFactory().create(format).format());
        }
    }

    @Test
    void gherkinOutlineIsValid() throws IOException {
        String text = new GherkinFormatter().render(outline());
        assertTrue(text.contains("  Scenario Outline: Attempts <count>\n"), text);
        assertTrue(text.contains("    Examples:\n      | count | outcome        |\n      | 3     | locks \\| waits |\n"), text);
        var messages = GherkinParser.builder().build()
                .parse("lock.feature", text.getBytes(StandardCharsets.UTF_8)).toList();
        assertTrue(messages.stream().noneMatch(message -> message.getParseError().isPresent()));
    }

    @Test
    void markdownOutlineHasATable() {
        String text = new MarkdownFormatter().render(outline());
        assertTrue(text.contains("| count | outcome |\n| --- | --- |\n| 3 | locks \\| waits |\n"), text);
    }

    @Test
    void jsonOutlineHasExamples() throws IOException {
        JsonNode json = new ObjectMapper().readTree(new JsonFormatter().render(outline()));
        assertEquals("count", json.at("/scenarios/0/examples/header/0").asText());
        assertEquals("locks | waits", json.at("/scenarios/0/examples/rows/0/1").asText());
    }
}
