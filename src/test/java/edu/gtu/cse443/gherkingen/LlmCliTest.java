package edu.gtu.cse443.gherkingen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.gtu.cse443.gherkingen.cli.CommandLineInterface;
import edu.gtu.cse443.gherkingen.control.LlmSetup;
import edu.gtu.cse443.gherkingen.control.UserInteraction;
import edu.gtu.cse443.gherkingen.llm.LlmServiceGateway;
import edu.gtu.cse443.gherkingen.llm.LlmUnavailableException;
import io.cucumber.gherkin.GherkinParser;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** UC-9 with a stand-in for the LLM Service; no request leaves the machine. */
class LlmCliTest {
    private static final String KEY = "secret-test-key-123";

    @TempDir
    Path temp;

    private final Map<String, String> answers = new HashMap<>();
    private final List<String> sent = new ArrayList<>();
    private final List<String> questions = new ArrayList<>();
    private boolean consent = true;
    private boolean accept = true;
    private Path configuration;
    private Path marker;
    private StringWriter out;
    private StringWriter err;

    @BeforeEach
    void configure() throws IOException {
        configuration = Files.writeString(temp.resolve("gherkingen.properties"),
                "llm.endpoint=https://llm.example.test/v1/chat/completions\nllm.model=test-model\n");
        marker = temp.resolve("home/llm-consent");
    }

    private int run(String requirements, String... options) throws IOException {
        Path input = Files.writeString(temp.resolve("notes.txt"), requirements);
        LlmServiceGateway gateway = text -> {
            sent.add(text);
            String answer = answers.get(text);
            if (answer == null) throw new LlmUnavailableException("timeout");
            return answer;
        };
        UserInteraction user = new UserInteraction() {
            @Override
            public boolean confirmOverwrite(Path path) {
                return true;
            }

            @Override
            public boolean confirmThirdPartyUse() {
                questions.add("consent");
                return consent;
            }

            @Override
            public boolean acceptNormalization(String original, String normalized) {
                questions.add(original + " -> " + normalized);
                return accept;
            }
        };
        var setup = new LlmSetup(configuration, marker,
                name -> name.equals("GHERKINGEN_LLM_API_KEY") ? KEY : null, (settings, key) -> gateway);
        out = new StringWriter();
        err = new StringWriter();
        List<String> arguments = new ArrayList<>(List.of("generate", input.toString(), "-o",
                temp.resolve("out").toString()));
        arguments.addAll(List.of(options));
        return CommandLineInterface.run(arguments.toArray(String[]::new), new PrintWriter(out, true),
                new PrintWriter(err, true), new CommandLineInterface.Context(setup, writer -> user));
    }

    private String output() throws IOException {
        return Files.readString(temp.resolve("out/notes.feature"));
    }

    @Test
    void anAcceptedRewriteBecomesATaggedScenarioInInputOrder() throws IOException {
        answers.put("Users should get an email after a reset",
                "When the user resets the password, the system shall send a confirmation email.");
        int exit = run("""
                A: When the user logs in, the system shall greet the user.
                B: Users should get an email after a reset
                C: When the user logs out, the system shall end the session.
                """, "--llm", "--negative");
        assertEquals(0, exit, out.toString() + err);
        String feature = output();
        assertTrue(feature.contains("  @B @positive @llm-normalized\n"
                + "  Scenario: The user resets the password\n"), feature);
        assertTrue(feature.contains("@B @negative @llm-normalized"), feature);
        assertTrue(feature.indexOf("@A @positive") < feature.indexOf("@B @positive"));
        assertTrue(feature.indexOf("@B @positive") < feature.indexOf("@C @positive"));
        assertTrue(out.toString().contains("3 read | 3 valid | 0 invalid | 1 normalized | 6 scenarios"), out.toString());
        assertTrue(GherkinParser.builder().build().parse(temp.resolve("out/notes.feature"))
                .noneMatch(message -> message.getParseError().isPresent()));
        assertEquals(List.of("Users should get an email after a reset"), sent, "only free text is sent");
    }

    @Test
    void everyFailureMarksOnlyItsRequirementAndGenerationContinues() throws IOException {
        answers.put("not ears", "The users are happy.");
        answers.put("two lines", "The system shall log.\nThe system shall sleep.");
        answers.put("control", "The system shall beep\u0007.");
        answers.put("quoted", "\"The system shall keep a log.\"");
        int exit = run("""
                L1: not ears
                L2: two lines
                L3: no answer
                L4: control
                L5: quoted
                """, "--llm");
        assertEquals(1, exit, out.toString() + err);
        String report = out.toString();
        assertTrue(report.contains("L1 INPUT ERROR: normalization failed"), report);
        assertTrue(report.contains("L2 INPUT ERROR: normalization failed"), report);
        assertTrue(report.contains("L3 INPUT ERROR: LLM service unavailable"), report);
        assertTrue(report.contains("L4 INPUT ERROR: normalization failed"), report);
        assertTrue(report.contains("5 read | 1 valid | 4 invalid | 1 normalized | 1 scenarios"), report);
        assertTrue(output().contains("Then the system keeps a log"));
    }

    @Test
    void aRejectedRewriteIsReported() throws IOException {
        accept = false;
        answers.put("make it fast", "The system shall be fast.");
        assertEquals(1, run("make it fast\n", "--llm"));
        assertTrue(out.toString().contains("normalization rejected"), out.toString());
        assertFalse(Files.exists(temp.resolve("out/notes.feature")));
    }

    @Test
    void nothingIsSentWithoutConsentAndTheQuestionReturnsNextTime() throws IOException {
        consent = false;
        assertEquals(1, run("first thought\nsecond thought\n", "--llm"));
        assertTrue(sent.isEmpty());
        assertEquals(List.of("consent"), questions, "asked once for the whole run");
        assertFalse(Files.exists(marker));
        assertTrue(out.toString().contains("free text requires LLM normalization"));
    }

    @Test
    void consentIsAskedOnlyTheFirstTime() throws IOException {
        answers.put("idea", "The system shall work.");
        run("idea\n", "--llm", "--preview-only");
        run("idea\n", "--llm", "--preview-only");
        assertEquals(1, questions.stream().filter("consent"::equals).count(), questions.toString());
        assertTrue(Files.exists(marker));
    }

    @Test
    void withoutTheOptionNothingIsSent() throws IOException {
        assertEquals(1, run("idea\n"));
        assertTrue(sent.isEmpty());
        assertTrue(questions.isEmpty());
        assertTrue(out.toString().contains("free text requires LLM normalization"));
    }

    @Test
    void theKeyNeverAppearsInOutputOrFiles() throws IOException {
        answers.put("idea", "The system shall work.");
        run("idea\nother idea\n", "--llm", "--verbose", "--report", temp.resolve("errors.txt").toString());
        assertFalse(out.toString().contains(KEY));
        assertFalse(err.toString().contains(KEY));
        try (var files = Files.walk(temp)) {
            for (Path file : files.filter(Files::isRegularFile).toList()) {
                assertFalse(Files.readString(file).contains(KEY), file.toString());
            }
        }
    }

    @Test
    void aBadConfigurationStopsTheRunBeforeAnythingIsSent() throws IOException {
        for (String properties : List.of("llm.model=m\n", "llm.endpoint=https://x.test/v1\n",
                "llm.endpoint=http://x.test/v1\nllm.model=m\n", "llm.endpoint=:::\nllm.model=m\n",
                "llm.endpoint=https://x.test/v1\nllm.model=\\uZZZZ\n",
                "llm.endpoint=https://x.test/v1\nllm.model=m\nllm.apiKeyVariable=NOT_SET\n")) {
            Files.writeString(configuration, properties);
            assertEquals(2, run("idea\n", "--llm"), properties);
            assertTrue(err.toString().startsWith("INPUT ERROR: "), err.toString());
        }
        Files.delete(configuration);
        assertEquals(2, run("idea\n", "--llm"));
        assertTrue(sent.isEmpty());
    }
}
