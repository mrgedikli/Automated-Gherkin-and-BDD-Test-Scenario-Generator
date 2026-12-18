package edu.gtu.cse443.gherkingen;

import edu.gtu.cse443.gherkingen.cli.CommandLineInterface;
import io.cucumber.gherkin.GherkinParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class GherkinGenTest {
    @TempDir Path temp;
    private final StringWriter out = new StringWriter();
    private final StringWriter err = new StringWriter();

    private int run(String... args) {
        return CommandLineInterface.run(args, new PrintWriter(out, true), new PrintWriter(err, true));
    }

    @Test
    void usageNamesTheGenerateCommand() {
        assertEquals(0, run("generate", "--help"));
        assertTrue(out.toString().contains("gherkingen generate"));
    }

    @Test
    void theHelpStatesWhereOutputGoesAndTheExitCodes() {
        assertEquals(0, run("generate", "--help"));
        String help = out.toString();
        assertTrue(help.contains("standard output") && help.contains("standard error"), help);
        assertTrue(help.contains("Exit codes: 0 success, 1 some requirements are invalid"), help);
    }

    @Test
    void theStatedStreamsAreTheRealOnes() {
        // Invalid requirements: the report is on the standard output, the exit code is 1.
        assertEquals(1, run("generate", "samples/payment.txt", "--preview-only"));
        assertTrue(out.toString().contains("ERROR REPORT"), out.toString());
        assertEquals("", err.toString());
        out.getBuffer().setLength(0);
        // A missing file: INPUT ERROR on the standard error, nothing on the standard output, exit code 2.
        assertEquals(2, run("generate", "no-such-file.txt"));
        assertTrue(err.toString().contains("INPUT ERROR"), err.toString());
        assertEquals("", out.toString().replaceAll("\\s+", ""));
    }

    @Test
    void loginMatchesExpectedFileAndCucumberParsesSixScenarios() throws Exception {
        Path directory = temp.resolve("new folder");
        assertEquals(0, run("generate", "samples/login.txt", "--in", "ears", "-o", directory.toString()));
        Path file = directory.resolve("user_login.feature");
        assertArrayEquals(Files.readAllBytes(Path.of("samples/expected/user_login.feature")),
                Files.readAllBytes(file));
        assertTrue(out.toString().contains(Files.readString(file)));
        assertTrue(out.toString().contains("6 read | 6 valid | 0 invalid | 0 normalized | 6 scenarios"));
        assertEquals("", err.toString());
        var messages = GherkinParser.builder().includePickles(true).build().parse(file).toList();
        assertTrue(messages.stream().noneMatch(m -> m.getParseError().isPresent()));
        assertEquals(6, messages.stream().filter(m -> m.getPickle().isPresent()).count());
    }

    @Test
    void previewWritesNothing() {
        Path directory = temp.resolve("unused");
        assertEquals(0, run("generate", "samples/login.txt", "--preview-only", "-o", directory.toString()));
        assertTrue(out.toString().contains("Feature: User login"));
        assertFalse(Files.exists(directory));
    }

    @Test
    void paymentReportsBothErrorsAndExportsOtherLines() throws Exception {
        assertEquals(1, run("generate", "samples/payment.txt", "-o", temp.toString()));
        String log = out.toString();
        assertTrue(log.contains("Line 4 REQ-4 INPUT ERROR: missing response clause"));
        assertTrue(log.contains("Line 9 REQ-2 INPUT ERROR: duplicate requirement ID"));
        assertTrue(log.contains("10 read | 8 valid | 2 invalid | 0 normalized | 8 scenarios"));
        String content = Files.readString(temp.resolve("payment.feature"));
        assertTrue(content.contains("Given the system is running"));
        assertFalse(content.contains("@REQ-4 "));
        assertFalse(content.contains("discount code"));
    }

    @Test
    void badLinesDoNotCreateFiles() throws Exception {
        Path file = Files.writeString(temp.resolve("bad.md"), "# comment\n\nWhen x, broken.\n"
                + "If a, the system shall do something.\nWhen x, while y, the system shall respond.");
        assertEquals(1, run("generate", file.toString(), "-o", temp.toString()));
        assertTrue(out.toString().contains("Line 3 L3"));
        assertTrue(out.toString().contains("3 read | 0 valid | 3 invalid"));
        assertFalse(Files.exists(temp.resolve("bad.feature")));
    }

    @Test
    void exportSkipsExistingFileWhenConfirmationIsDenied() throws Exception {
        Path target = Files.writeString(temp.resolve("user_login.feature"), "original");
        CliRun denied = CliRun.generate("samples/login.txt", "-o", temp);
        assertEquals(0, denied.exit(), denied.err());
        assertTrue(denied.out().contains("Skipped: " + target));
        assertEquals("original", Files.readString(target));
    }

    @Test
    void missingInputIsFatal() {
        assertEquals(2, run("generate", temp.resolve("absent.txt").toString()));
        assertTrue(err.toString().contains("absent.txt"));
    }

    @Test
    void groupsInInputOrderAndPreservesQuotedCommas() throws Exception {
        Path file = Files.writeString(temp.resolve("groups.md"), """
                Feature: First
                When the user clicks "Save, exit", the system shall notify the user.
                Feature: Second
                While connected, the client shall be ready.
                Feature: First
                The system shall have a name.
                """);
        assertEquals(0, run("generate", file.toString(), "-o", temp.toString()));
        String first = Files.readString(temp.resolve("first.feature"));
        assertTrue(first.contains("Then the system notifies the user"));
        assertTrue(first.contains("Then the system has a name"));
        assertTrue(first.indexOf("@L2 ") < first.indexOf("@L6 "));
        assertTrue(Files.readString(temp.resolve("second.feature")).contains("Then the client is ready"));
    }
}
