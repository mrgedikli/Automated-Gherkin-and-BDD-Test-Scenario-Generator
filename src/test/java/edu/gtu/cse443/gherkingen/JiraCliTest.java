package edu.gtu.cse443.gherkingen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.gtu.cse443.gherkingen.cli.CommandLineInterface;
import edu.gtu.cse443.gherkingen.control.JiraSetup;
import edu.gtu.cse443.gherkingen.control.LlmSetup;
import edu.gtu.cse443.gherkingen.control.UserInteraction;
import edu.gtu.cse443.gherkingen.jira.FakeJira;
import edu.gtu.cse443.gherkingen.jira.HttpJiraGateway;
import edu.gtu.cse443.gherkingen.jira.JiraIssue;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The Jira commands against a Jira on this computer: requirements come in, feature files go back. */
class JiraCliTest {
    static final String TOKEN = "secret-jira-token-456";
    private static final String BASIC = "Basic " + Base64.getEncoder()
            .encodeToString(("me@example.test:" + TOKEN).getBytes(StandardCharsets.UTF_8));

    @TempDir
    Path temp;

    private FakeJira jira;
    private Path configuration;
    private String token = TOKEN;
    private boolean answer = true;
    private final List<String> questions = new ArrayList<>();
    private StringWriter out;
    private StringWriter err;

    @BeforeEach
    void start() throws IOException {
        jira = new FakeJira(BASIC)
                .with(new JiraIssue("SHOP-1", "Add to cart",
                        "As a customer, I want to add items to the cart, so that I can buy them.\n"
                                + "* Given the product is in stock\n* When the customer adds it\n"
                                + "* Then the cart shows it", "Cart", "Story", ""))
                .with(new JiraIssue("SHOP-2", "Out of stock",
                        "If the product is out of stock, then the system shall display the message \"Out of stock\".",
                        "Cart", "Story", ""))
                .with(new JiraIssue("SHOP-3", "Make it fast", "", "", "Task", ""));
        configuration = Files.writeString(temp.resolve("gherkingen.properties"),
                "jira.url=" + jira.url() + "\njira.user=me@example.test\njira.tokenVariable=TEST_JIRA_TOKEN\n");
    }

    @AfterEach
    void stop() {
        jira.close();
    }

    private int run(String... arguments) {
        UserInteraction user = new UserInteraction() {
            @Override
            public boolean confirmOverwrite(Path path) {
                questions.add("overwrite " + path.getFileName());
                return answer;
            }

            @Override
            public boolean confirmThirdPartyUse() {
                return false;
            }

            @Override
            public boolean acceptNormalization(String original, String normalized) {
                return false;
            }

            @Override
            public boolean confirmJiraUpload(String address, String key, List<Path> files) {
                questions.add("upload " + files.size() + " to " + key + " at " + address);
                return answer;
            }
        };
        var setup = new JiraSetup(configuration, name -> name.equals("TEST_JIRA_TOKEN") ? token : null,
                HttpJiraGateway::new);
        var llm = new LlmSetup(temp.resolve("none.properties"), temp.resolve("consent"), name -> null, null);
        out = new StringWriter();
        err = new StringWriter();
        return CommandLineInterface.run(arguments, new PrintWriter(out, true), new PrintWriter(err, true),
                new CommandLineInterface.Context(llm, writer -> user, false, null, setup));
    }

    private Path requirements() {
        return temp.resolve("jira.txt");
    }

    @Test
    void importedIssuesBecomeARequirementsFileThatGenerateReads() throws IOException {
        assertEquals(0, run("jira", "import", "SHOP-1", "SHOP-2", "-o", requirements().toString()),
                out.toString() + err);
        String text = Files.readString(requirements());
        assertTrue(text.contains("Feature: Cart"), text);
        assertTrue(text.contains("SHOP-1: As a customer, I want to add items to the cart"), text);
        assertTrue(text.contains("SHOP-2: If the product is out of stock"), text);
        assertTrue(out.toString().contains("1 user stories, 1 EARS requirements, 0 free text"), out.toString());

        CliRun generated = CliRun.generate(requirements(), "--negative", "-o", temp.resolve("features"));
        assertEquals(0, generated.exit(), generated.err());
        // A user story is a feature of its own; the EARS requirement joins the feature of its epic.
        String all;
        try (var files = Files.list(temp.resolve("features"))) {
            all = files.map(file -> {
                try {
                    return Files.readString(file);
                } catch (IOException e) {
                    throw new IllegalStateException(e);
                }
            }).reduce("", String::concat);
        }
        assertTrue(all.contains("@SHOP-1"), all);
        assertTrue(all.contains("@SHOP-2"), all);
        assertTrue(all.contains("Given the product is in stock"), all);
        assertTrue(Files.exists(temp.resolve("features/cart.feature")));
    }

    @Test
    void aQueryImportsEveryIssueItFindsAndSaysWhatNeedsRewriting() throws IOException {
        assertEquals(0, run("jira", "import", "--jql", "project = SHOP", "-o", requirements().toString()),
                out.toString() + err);
        assertTrue(out.toString().contains("Imported 3 issues"), out.toString());
        assertTrue(out.toString().contains("1 issues hold neither a user story"), out.toString());
        assertTrue(Files.readString(requirements()).contains("SHOP-3: Make it fast"));
    }

    @Test
    void anExistingFileIsReplacedOnlyAfterAYes() throws IOException {
        Files.writeString(requirements(), "keep me\n");
        answer = false;
        assertEquals(0, run("jira", "import", "SHOP-1", "-o", requirements().toString()));
        assertEquals("keep me\n", Files.readString(requirements()));
        assertTrue(out.toString().contains("Skipped"), out.toString());
        assertEquals(List.of("overwrite jira.txt"), questions);
        answer = true;
        assertEquals(0, run("jira", "import", "SHOP-1", "-o", requirements().toString()));
        assertTrue(Files.readString(requirements()).contains("SHOP-1"));
    }

    @Test
    void mistakesAreInputErrorsAndNeverShowTheToken() {
        assertEquals(2, run("jira", "import"));
        assertTrue(err.toString().contains("either issue keys or --jql"), err.toString());
        assertEquals(2, run("jira", "import", "SHOP-1", "--jql", "project = SHOP"));
        assertEquals(2, run("jira", "import", "not a key"));
        assertTrue(err.toString().contains("is not an issue key"), err.toString());
        assertEquals(2, run("jira", "import", "SHOP-99"));
        assertTrue(err.toString().contains("INPUT ERROR: Jira:"), err.toString());
        assertEquals(2, run("jira", "import", "--jql", "bad = 1"));
        assertTrue(err.toString().contains("unknown field 'bad'"), err.toString());
        token = "wrong";
        assertEquals(2, run("jira", "import", "SHOP-1", "-o", requirements().toString()));
        assertTrue(err.toString().contains("refused the login"), err.toString());
        token = null;
        assertEquals(2, run("jira", "import", "SHOP-1"));
        assertTrue(err.toString().contains("TEST_JIRA_TOKEN is not set"), err.toString());
        assertFalse((out.toString() + err).contains(TOKEN));
        assertFalse(Files.exists(requirements()));
    }

    @Test
    void aMissingOrBrokenConfigurationIsAnInputError() throws IOException {
        Files.delete(configuration);
        assertEquals(2, run("jira", "import", "SHOP-1"));
        assertTrue(err.toString().contains("does not exist"), err.toString());
        for (String broken : List.of("jira.user=x\n", "jira.url=http://jira.example.test\n", "jira.url=:::\n",
                "jira.url=https://j.test\njira.flavor=cloudy\n", "jira.url=https://j.test\\u12\n")) {
            Files.writeString(configuration, broken);
            assertEquals(2, run("jira", "import", "SHOP-1"), broken);
            assertTrue(err.toString().startsWith("INPUT ERROR"), broken + err);
        }
    }

    @Test
    void nothingIsSentWithoutAYes() throws IOException {
        Path feature = Files.writeString(temp.resolve("cart.feature"), "Feature: Cart\n  Scenario: A\n    Given x\n");
        answer = false;
        assertEquals(1, run("jira", "publish", "SHOP-1", feature.toString()));
        assertTrue(out.toString().contains("Nothing was sent"), out.toString());
        assertEquals(1, questions.size());
        assertTrue(questions.get(0).contains("upload 1 to SHOP-1 at " + jira.url()), questions.get(0));
        assertTrue(jira.requests.isEmpty());
    }

    @Test
    void publishAttachesTheFilesAndAddsOneComment() throws IOException {
        Path first = Files.writeString(temp.resolve("cart.feature"),
                "Feature: Cart\n  Scenario: A\n    Given x\n  Scenario Outline: B\n    Given y\n");
        Path second = Files.writeString(temp.resolve("login.feature"), "Feature: Login\n  Scenario: C\n    Given z\n");
        assertEquals(0, run("jira", "publish", "shop-1", first.toString(), second.toString()),
                out.toString() + err);
        assertTrue(out.toString().contains("Attached 2 files to SHOP-1"), out.toString());
        assertEquals(2, jira.seen("POST", "/rest/api/2/issue/SHOP-1/attachments").size());
        String comment = jira.seen("POST", "/rest/api/2/issue/SHOP-1/comment").get(0).body();
        assertTrue(comment.contains("cart.feature, login.feature (3 scenarios)"), comment);
    }

    @Test
    void yesSkipsTheQuestionAndNoCommentSkipsTheComment() throws IOException {
        Path feature = Files.writeString(temp.resolve("cart.feature"), "Feature: Cart\n  Scenario: A\n    Given x\n");
        answer = false;
        assertEquals(0, run("jira", "publish", "SHOP-1", feature.toString(), "--yes", "--no-comment"),
                out.toString() + err);
        assertTrue(questions.isEmpty());
        assertEquals(1, jira.seen("POST", "/rest/api/2/issue/SHOP-1/attachments").size());
        assertTrue(jira.seen("POST", "/rest/api/2/issue/SHOP-1/comment").isEmpty());
    }

    @Test
    void publishRefusesAWrongKeyAFileThatIsMissingAndAnIssueThatDoesNotExist() throws IOException {
        Path feature = Files.writeString(temp.resolve("cart.feature"), "Feature: Cart\n");
        assertEquals(2, run("jira", "publish", "nokey", feature.toString(), "--yes"));
        assertEquals(2, run("jira", "publish", "SHOP-1", temp.resolve("missing.feature").toString(), "--yes"));
        assertTrue(err.toString().contains("the file does not exist"), err.toString());
        assertEquals(2, run("jira", "publish", "SHOP-99", feature.toString(), "--yes"));
        assertTrue(err.toString().contains("INPUT ERROR: Jira:"), err.toString());
        assertTrue(jira.seen("POST", "/rest/api/2/issue/SHOP-1").isEmpty());
    }

    @Test
    void jiraAppearsInTheHelp() {
        assertEquals(0, run("--help"));
        assertTrue(out.toString().contains("jira"), out.toString());
        assertEquals(0, run("jira", "--help"));
        assertTrue(out.toString().contains("import") && out.toString().contains("publish"), out.toString());
        assertEquals(0, run("jira", "import", "--help"));
        assertEquals(0, run("jira", "publish", "--help"));
    }

    @Test
    void scenariosGeneratedFromJiraIssuesRunInCucumber() throws IOException {
        assertEquals(0, run("jira", "import", "SHOP-1", "SHOP-2", "-o", requirements().toString()),
                out.toString() + err);
        Path features = temp.resolve("features");
        CliRun generated = CliRun.generate(requirements(), "--negative", "--boundary", "-o", features);
        assertEquals(0, generated.exit(), generated.err());
        byte status = io.cucumber.core.cli.Main.run(new String[] {"--glue",
                "edu.gtu.cse443.gherkingen.cucumber.glue", "--plugin", "summary", "--monochrome",
                features.toString()}, Thread.currentThread().getContextClassLoader());
        assertEquals(0, status);
    }
}
