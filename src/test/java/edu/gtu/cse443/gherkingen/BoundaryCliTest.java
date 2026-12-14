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

/** FR-29: Scenario Outlines around numeric limits. */
class BoundaryCliTest {
    @TempDir
    Path temp;

    private String feature(String requirements) throws IOException {
        Path input = Files.writeString(temp.resolve("limits.txt"), requirements);
        // A new directory per call: an existing file would make the CLI ask before overwriting it.
        Path directory = Files.createTempDirectory(temp, "out");
        CliRun run = CliRun.generate(input, "--boundary", "-o", directory);
        assertEquals(0, run.exit(), run.out() + run.err());
        Path output = directory.resolve("limits.feature");
        var messages = GherkinParser.builder().build().parse(output).toList();
        assertTrue(messages.stream().noneMatch(message -> message.getParseError().isPresent()));
        return Files.readString(output).replaceAll("(?<=[^ \\n]) +\\|", " |");
    }

    /** The values and outcomes of the Examples table, one row per line. */
    private String rows(String condition) throws IOException {
        String feature = feature("If " + condition + ", then the system shall warn the user.\n");
        return feature.substring(feature.indexOf("Examples:"))
                .lines().skip(2).map(String::strip).reduce("", (all, line) -> all + line + "\n")
                .replace("warns the user", "yes").replace("does not warn the user", "no");
    }

    @Test
    void theSampleGivesTheOutputOfTheRad() throws IOException {
        CliRun run = CliRun.generate("samples/security.txt", "--negative", "--boundary", "-o", temp);
        assertEquals(0, run.exit(), run.err());
        assertEquals(Files.readString(Path.of("samples/expected/account_security.feature")).replace("\r\n", "\n"),
                Files.readString(temp.resolve("account_security.feature")));
        assertTrue(run.out().contains("5 scenarios"), run.out());
        assertTrue(run.out().contains("positive: 2 | negative: 2 | boundary outlines: 1"), run.out());
    }

    @Test
    void boundaryScenariosAreOptional() {
        CliRun run = CliRun.generate("samples/security.txt", "--preview-only");
        assertFalse(run.out().contains("@boundary"));
    }

    @Test
    void eachComparisonDecidesWhereTheResponseOccurs() throws IOException {
        assertEquals("| 4 | no |\n| 5 | no |\n| 6 | yes |\n", rows("the cart holds more than 5 items"));
        assertEquals("| 4 | yes |\n| 5 | no |\n| 6 | no |\n", rows("the cart holds fewer than 5 items"));
        assertEquals("| 4 | no |\n| 5 | yes |\n| 6 | yes |\n", rows("the cart holds at least 5 items"));
        assertEquals("| 4 | yes |\n| 5 | yes |\n| 6 | no |\n", rows("the cart holds at most 5 items"));
        assertEquals("| 4 | yes |\n| 5 | yes |\n| 6 | no |\n", rows("the cart holds no more than 5 items"));
        assertEquals("| 4 | no |\n| 5 | yes |\n| 6 | no |\n", rows("the cart holds exactly 5 items"));
        assertEquals("| 4 | no |\n| 5 | yes |\n| 6 | yes |\n", rows("the cart holds 5 or more items"));
        assertEquals("| 4 | yes |\n| 5 | yes |\n| 6 | no |\n", rows("the cart holds five or fewer items"));
    }

    @Test
    void aRangeIsTestedAtBothEnds() throws IOException {
        assertEquals("| 7 | no |\n| 8 | yes |\n| 9 | yes |\n| 63 | yes |\n| 64 | yes |\n| 65 | no |\n",
                rows("the password has between 8 and 64 characters"));
    }

    @Test
    void theComparisonWordsAreReplacedByTheValue() throws IOException {
        String feature = feature("If the upload exceeds 2.5 MB, then the system shall reject the file.\n");
        assertTrue(feature.contains("  Scenario Outline: The upload is <value> MB\n"
                + "    When the upload is <value> MB\n    Then the system <outcome>\n"), feature);
        assertTrue(feature.contains("| 2.4 | does not reject the file |"), feature);
        assertTrue(feature.contains("| 2.6 | rejects the file |"), feature);
    }

    @Test
    void aComparisonAfterANounKeepsTheSentenceReadable() throws IOException {
        String feature = feature("When the user uploads a file larger than 5 MB, the system shall reject it.\n");
        assertTrue(feature.contains("When the user uploads a file of <value> MB\n"), feature);
    }

    @Test
    void aLimitInTheResponseIsAcceptedOrRejected() throws IOException {
        String feature = feature("When the user signs up, the system shall send an email within 30 seconds.\n");
        assertTrue(feature.contains("    Then a value of <value> is <verdict> for "
                + "\"the system sends an email within 30 seconds\"\n"), feature);
        assertTrue(feature.contains("| 30 | accepted |\n      | 31 | rejected |"), feature);
    }

    @Test
    void everyResponseOfACompoundRequirementHasItsColumn() throws IOException {
        String feature = feature("If the user fails 3 times, then the system shall lock the account, "
                + "and the system shall send an alert.\n");
        assertTrue(feature.contains("    Then the system <outcome>\n    And the system <outcome 2>\n"), feature);
        assertTrue(feature.contains("| 3 | locks the account | sends an alert |"), feature);
    }

    @Test
    void numbersThatAreNotLimitsAreLeftAlone() throws IOException {
        String feature = feature("""
                When the user opens page 2, the system shall show version 3.
                When the user clicks "Retry 3 times", the system shall retry.
                When the user types <name> 3 times, the system shall stop.
                """);
        assertFalse(feature.contains("@boundary"), feature);
    }

    @Test
    void aSharedPlaceholderStaysOutOfTheBackground() throws IOException {
        String feature = feature("""
                While the queue holds more than 5 files, the system shall warn the user.
                While the queue holds more than 5 files, the system shall pause uploads.
                """);
        assertFalse(feature.substring(0, feature.indexOf("@L1")).contains("<"), feature);
    }

    @Test
    void thousandsSeparatorsDoNotSplitTheCondition() throws IOException {
        String feature = feature("If the file has more than 1,000 records, then the system shall split it.\n");
        assertTrue(feature.contains("When the file has more than 1,000 records\n"), feature);
        assertTrue(feature.contains("| 1001 | splits it |"), feature);
    }

    @Test
    void aLimitAfterTheNounIsReadTheRightWayRound() throws IOException {
        assertEquals("| 4 | yes |\n| 5 | yes |\n| 6 | no |\n", rows("the cart holds 5 items or fewer"));
        assertEquals("| 4 | no |\n| 5 | yes |\n| 6 | yes |\n", rows("the cart holds 5 items or more"));
        assertEquals("| 4 | yes |\n| 5 | yes |\n| 6 | no |\n",
                rows("the cart holds less than or equal to 5 items"));
        String feature = feature("If the cart holds 5 items or fewer, then the system shall warn the user.\n");
        assertTrue(feature.contains("When the cart holds <count> items\n"), feature);
    }

    @Test
    void compoundNumberWordsAreReadWhole() throws IOException {
        for (String number : new String[] {"twenty five", "twenty-five"}) {
            assertEquals("| 24 | no |\n| 25 | no |\n| 26 | yes |\n",
                    rows("the cart holds more than " + number + " items"), number);
        }
        assertEquals("| 104 | no |\n| 105 | yes |\n| 106 | yes |\n",
                rows("the cart holds at least one hundred and five items"));
        assertEquals("| 19 | no |\n| 20 | yes |\n| 21 | yes |\n| 29 | yes |\n| 30 | yes |\n| 31 | no |\n",
                rows("the cart holds between twenty and thirty items"));
    }

    @Test
    void negativeLimitsAndValuesBelowZeroAreTested() throws IOException {
        assertEquals("| -6 | yes |\n| -5 | no |\n| -4 | no |\n", rows("the temperature falls below -5 degrees"));
        assertEquals("| -6 | yes |\n| -5 | no |\n| -4 | no |\n", rows("the temperature is below minus 5 degrees"));
        assertEquals("| -1 | yes |\n| 0 | no |\n| 1 | no |\n", rows("the temperature falls below 0 degrees"));
        assertEquals("| -1 | no |\n| 0 | no |\n| 1 | yes |\n", rows("the account balance is above 0 percent"));
        assertEquals("| 0 | no |\n| 1 | yes |\n", rows("the cart holds more than 0 items"));
    }

    @Test
    void aPlaceholderInTheRequirementIsExplained() throws IOException {
        Path input = Files.writeString(temp.resolve("angle.txt"),
                "R: When the user sends <count> more than 3 times, the system shall stop.\n");
        CliRun run = CliRun.generate(input, "--boundary", "--preview-only");
        assertEquals(0, run.exit(), run.out() + run.err());
        assertTrue(run.out().contains("Line 1 R WARNING: boundary scenario skipped: <count>"), run.out());
        assertFalse(run.out().contains("@boundary"), run.out());
        assertFalse(CliRun.generate(input, "--preview-only").out().contains("WARNING"));
    }

    @Test
    void jsonCarriesTheExamples() throws IOException {
        CliRun run = CliRun.generate("samples/security.txt", "--boundary", "--out", "json", "-o", temp);
        assertEquals(0, run.exit(), run.err());
        String json = Files.readString(temp.resolve("account_security.json"));
        assertTrue(json.contains("\"kind\" : \"boundary\""), json);
        assertTrue(json.contains("\"examples\""), json);
    }
}
