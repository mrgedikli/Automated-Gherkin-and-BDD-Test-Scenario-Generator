package edu.gtu.cse443.gherkingen;

import edu.gtu.cse443.gherkingen.cli.CommandLineInterface;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/** Ordinary requirement sentences that were rejected or turned into wrong English. */
class SentenceHandlingCliTest {
    @TempDir Path temp;
    private final StringWriter out = new StringWriter();
    private final StringWriter err = new StringWriter();

    private int preview(String content, String... options) throws IOException {
        Path input = temp.resolve("input.txt");
        Files.writeString(input, content);
        String[] args = new String[options.length + 3];
        args[0] = "generate";
        args[1] = input.toString();
        args[2] = "--preview-only";
        System.arraycopy(options, 0, args, 3, options.length);
        return CommandLineInterface.run(args, new PrintWriter(out, true), new PrintWriter(err, true));
    }

    private void assertContains(String expected) {
        assertTrue(out.toString().contains(expected), () -> "missing <" + expected + "> in:\n" + out);
    }

    @Test
    void commasInsideTheResponseAreKept() throws IOException {
        assertEquals(0, preview("REQ-1: When the user saves the profile, the system shall store the name, email and phone number.\n"));
        assertContains("When the user saves the profile");
        assertContains("Then the system stores the name, email and phone number");
    }

    @Test
    void commasInsideAConditionAreKept() throws IOException {
        assertEquals(0, preview("REQ-1: When the user enters a name, email and password, the system shall create the account.\n"));
        assertContains("When the user enters a name, email and password\n");
        assertContains("Then the system creates the account");
    }

    @Test
    void phraseBetweenShallAndTheVerbMovesBehindTheResponse() throws IOException {
        assertEquals(0, preview("REQ-1: If the upload fails, then the system shall, within 2 seconds, show an error.\n"));
        assertContains("Then the system shows an error within 2 seconds");
    }

    @Test
    void timeLimitWithoutCommasMovesBehindTheResponse() throws IOException {
        assertEquals(0, preview("When the user signs up, the system shall within 2 seconds send an email.\n"));
        assertContains("Then the system sends an email within 2 seconds");
    }

    @Test
    void compoundRequirementGivesOneThenPerResponseAndAWarning() throws IOException {
        assertEquals(0, preview("REQ-1: When the user pays, the system shall charge the card, and the system shall send a receipt.\n"));
        assertContains("Then the system charges the card\n    And the system sends a receipt");
        assertContains("REQ-1 WARNING: compound requirement");
        assertContains("1 read | 1 valid | 0 invalid");
    }

    @Test
    void adverbsAreNotConjugated() throws IOException {
        assertEquals(0, preview("""
                REQ-1: When the user logs out, the system shall automatically clear the session.
                REQ-2: The system shall only display active products.
                REQ-3: The system shall always encrypt passwords.
                REQ-4: If the account is locked, then the system shall not be accessible.
                REQ-5: The system shall always be available.
                REQ-6: The system shall supply a receipt.
                """));
        assertContains("Then the system automatically clears the session");
        assertContains("Then the system only displays active products");
        assertContains("Then the system always encrypts passwords");
        assertContains("Then the system is not accessible");
        assertContains("Then the system is always available");
        assertContains("Then the system supplies a receipt");
    }

    @Test
    void negativeScenarioWithAnAdverbStaysReadable() throws IOException {
        assertEquals(0, preview("REQ-1: When the user logs out, the system shall never keep the token.\n", "--negative"));
        assertContains("Then the system never keeps the token");
        assertContains("Then the system keeps the token");
    }

    @Test
    void quotedResponseTextKeepsItsWhitespaceAndAdjacentPunctuation() throws IOException {
        assertEquals(0, preview("""
                When the user pays, the system shall automatically display ("Out  of stock").
                """));
        assertContains("Then the system automatically displays (\"Out  of stock\")\n");
    }

    @Test
    void negativeScenarioKeepsQuotedResponseTextIntact() throws IOException {
        assertEquals(0, preview("""
                When the user pays, the system shall never display "Do  not retry".
                """, "--negative"));
        assertContains("Then the system never displays \"Do  not retry\"\n");
        assertContains("Then the system displays \"Do  not retry\"\n");
    }

    @Test
    void sentenceInCapitalsDoesNotGetMixedCase() throws IOException {
        assertEquals(0, preview("WHEN THE USER CLICKS HELP, THE SYSTEM SHALL OPEN THE HELP PAGE.\n"));
        assertContains("When the user clicks help");
        assertContains("Then the system opens the help page");
    }

    @Test
    void userStoryWithoutCommasIsAccepted() throws IOException {
        assertEquals(0, preview("As a user I want to reset my password so that I can sign in again\n"));
        assertContains("When the user tries to reset my password");
        assertContains("Then I can sign in again");
    }

    @Test
    void goalThatIsANounIsNotPhrasedAsAVerb() throws IOException {
        assertEquals(0, preview("As a manager, I want a sales dashboard.\n"));
        assertContains("When the manager requests a sales dashboard");
        assertContains("Then the manager gets a sales dashboard");
    }

    @Test
    void unreadableFileIsExplained() throws IOException {
        Path input = temp.resolve("latin.txt");
        Files.write(input, new byte[] {'c', 'a', 'f', (byte) 0xE9});
        assertEquals(2, CommandLineInterface.run(new String[] {"generate", input.toString()},
                new PrintWriter(out, true), new PrintWriter(err, true)));
        assertEquals(2, CommandLineInterface.run(new String[] {"generate", temp.resolve("none.txt").toString()},
                new PrintWriter(out, true), new PrintWriter(err, true)));
        assertTrue(err.toString().contains("the file is not valid UTF-8"), err::toString);
        assertTrue(err.toString().contains("the file does not exist"), err::toString);
    }
}
