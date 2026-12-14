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

class UserStoryCliTest {
    @TempDir Path temp;
    private final StringWriter out = new StringWriter();
    private final StringWriter err = new StringWriter();

    private int run(String... args) {
        return CommandLineInterface.run(args, new PrintWriter(out, true), new PrintWriter(err, true));
    }

    @Test
    void cartProducesThreeFeaturesAndFiveScenarios() throws Exception {
        assertEquals(0, run("generate", "samples/cart.txt", "--in", "story", "-o", temp.toString()));
        Path add = temp.resolve("add_items_to_the_cart.feature");
        Path remove = temp.resolve("remove_items_from_the_cart.feature");
        Path discount = temp.resolve("apply_a_discount_code.feature");
        assertEquals(2, scenarioCount(add));
        assertEquals(2, scenarioCount(remove));
        assertEquals(1, scenarioCount(discount));
        assertTrue(Files.readString(add).contains("so that I can buy several products in one order."));
        assertTrue(Files.readString(add).contains("Then the system displays the message \"Out of stock\""));
        assertTrue(Files.readString(remove).contains("@L8 @positive"));
        assertTrue(Files.readString(discount).contains("Then I pay a lower price"));
        assertTrue(out.toString().contains("3 read | 3 valid | 0 invalid | 0 normalized | 5 scenarios"));
        assertEquals("", err.toString());
    }

    @Test
    void autoDetectsMixedRequirementsAndKeepsCriterionLinesWithTheirStory() throws Exception {
        Path file = Files.writeString(temp.resolve("mixed.txt"), """
                Feature: Alerts
                REQ-1: When the alarm sounds, the system shall send an alert.
                STORY-1: As an operator, I want to review alerts.
                When I open alerts
                Then I see the new alert
                And I see its timestamp
                When I clear alerts
                Then the list is empty
                STORY-2: As an analyst, I want to review alerts.
                """);
        assertEquals(0, run("generate", file.toString(), "-o", temp.toString()));
        assertEquals(1, scenarioCount(temp.resolve("alerts.feature")));
        Path story = temp.resolve("review_alerts.feature");
        assertEquals(2, scenarioCount(story));
        assertTrue(Files.readString(story).contains("And I see its timestamp"));
        assertTrue(Files.readString(story).contains("@STORY-1 @positive"));
        assertEquals(1, scenarioCount(temp.resolve("review_alerts_2.feature")));
    }

    @Test
    void invalidStoryAndCriterionAreReportedWhileValidStoryIsExported() throws Exception {
        Path file = Files.writeString(temp.resolve("stories.md"), """
                STORY-1: As a shopper, I want .
                STORY-2: As a shopper, I want to see totals.
                Given the cart is open
                When I view totals
                STORY-3: As a shopper, I want to see shipping.
                When I open shipping
                Then I see delivery options
                """);
        assertEquals(1, run("generate", file.toString(), "--in", "story", "-o", temp.toString()));
        assertTrue(out.toString().contains("Line 1 STORY-1 INPUT ERROR: incomplete user story"));
        assertTrue(out.toString().contains("acceptance criterion on line 3 has no Then step"));
        assertFalse(Files.exists(temp.resolve("see_totals.feature")));
        assertEquals(1, scenarioCount(temp.resolve("see_shipping.feature")));
    }

    private long scenarioCount(Path feature) throws Exception {
        var messages = GherkinParser.builder().includePickles(true).build().parse(feature).toList();
        assertTrue(messages.stream().noneMatch(message -> message.getParseError().isPresent()));
        return messages.stream().filter(message -> message.getPickle().isPresent()).count();
    }
}
