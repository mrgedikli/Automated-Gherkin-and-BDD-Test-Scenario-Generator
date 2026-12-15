package edu.gtu.cse443.gherkingen.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.gtu.cse443.gherkingen.control.JiraSetup;
import edu.gtu.cse443.gherkingen.control.LlmSetup;
import edu.gtu.cse443.gherkingen.jira.FakeJira;
import edu.gtu.cse443.gherkingen.jira.HttpJiraGateway;
import edu.gtu.cse443.gherkingen.jira.JiraIssue;
import java.awt.Component;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** "File > Import from Jira" without a window on the screen, against a Jira on this computer. */
class JiraGuiTest {
    private static final String TOKEN = "secret-jira-token-456";

    @TempDir
    Path temp;

    private FakeJira jira;
    private String selection = "SHOP-1 SHOP-2";
    private String token = TOKEN;
    private final List<String> shown = new ArrayList<>();

    private final Dialogs dialogs = new Dialogs() {
        @Override
        public boolean confirm(Component parent, String title, String message, String yes, String no) {
            return true;
        }

        @Override
        public void show(Component parent, String title, String message) {
            shown.add(title + ": " + message);
        }

        @Override
        public Optional<Path> chooseInput(Component parent) {
            return Optional.empty();
        }

        @Override
        public Optional<Path> chooseDirectory(Component parent) {
            return Optional.empty();
        }

        @Override
        public Optional<Path> chooseReportFile(Component parent) {
            return Optional.empty();
        }

        @Override
        public Optional<String> askJiraSelection(Component parent) {
            return Optional.ofNullable(selection);
        }
    };

    @BeforeEach
    void start() throws IOException {
        String auth = "Basic " + Base64.getEncoder()
                .encodeToString(("me@example.test:" + TOKEN).getBytes(StandardCharsets.UTF_8));
        jira = new FakeJira(auth)
                .with(new JiraIssue("SHOP-1", "Out of stock",
                        "If the product is out of stock, then the system shall display the message \"Out of stock\".",
                        "Cart", "Story", ""))
                .with(new JiraIssue("SHOP-2", "Reset", "When the user resets the password, the system shall send "
                        + "an email.", "Cart", "Story", ""))
                .with(new JiraIssue("SHOP-3", "Make it fast", "", "", "Task", ""));
    }

    @AfterEach
    void stop() {
        jira.close();
    }

    private GraphicalInterface window() throws Exception {
        Path configuration = Files.writeString(temp.resolve("gherkingen.properties"),
                "jira.url=" + jira.url() + "\njira.user=me@example.test\njira.tokenVariable=TEST_JIRA_TOKEN\n");
        var setup = new JiraSetup(configuration, name -> name.equals("TEST_JIRA_TOKEN") ? token : null,
                HttpJiraGateway::new);
        GraphicalInterface[] window = new GraphicalInterface[1];
        SwingUtilities.invokeAndWait(() -> {
            window[0] = new GraphicalInterface(dialogs, LlmSetup.system(), setup);
            window[0].jiraFile = temp.resolve("home/jira-requirements.txt");
        });
        return window[0];
    }

    private void importIssues(GraphicalInterface window) throws Exception {
        SwingUtilities.invokeAndWait(window.jiraItem::doClick);
        window.jiraFinished.get(20, TimeUnit.SECONDS);
        SwingUtilities.invokeAndWait(() -> {});
    }

    @Test
    void importedIssuesFillTheInputAndGenerateReadsThem() throws Exception {
        GraphicalInterface window = window();
        importIssues(window);
        assertEquals(temp.resolve("home/jira-requirements.txt").toString(), window.inputField.getText());
        assertEquals("Imported 2 issues from Jira. Press Generate.", window.status.getText());
        assertTrue(window.jiraItem.isEnabled());
        SwingUtilities.invokeAndWait(() -> {
            window.directoryField.setText(temp.resolve("out").toString());
            window.generateButton.doClick();
        });
        window.finished.get(20, TimeUnit.SECONDS);
        SwingUtilities.invokeAndWait(() -> {});
        assertTrue(window.preview.getText().startsWith("Feature: Cart"), window.preview.getText());
        assertTrue(window.preview.getText().contains("@SHOP-1"), window.preview.getText());
        assertTrue(shown.isEmpty(), shown.toString());
    }

    @Test
    void aQueryWorksAndIssuesWithoutARequirementAreSaidToBeFreeText() throws Exception {
        selection = "project = SHOP";
        GraphicalInterface window = window();
        importIssues(window);
        assertEquals("Imported 3 issues from Jira. Press Generate.", window.status.getText());
        assertTrue(shown.get(0).contains("1 of 3 issues hold neither a user story"), shown.toString());
    }

    @Test
    void aFailureIsShownAsAnInputErrorWithoutTheToken() throws Exception {
        token = "wrong";
        GraphicalInterface window = window();
        importIssues(window);
        assertEquals("", window.inputField.getText());
        assertTrue(shown.get(0).startsWith("Import from Jira: INPUT ERROR: Jira refused the login"), shown.toString());
        assertFalse(shown.toString().contains(TOKEN));
        assertTrue(window.jiraItem.isEnabled());
        token = null;
        importIssues(window);
        assertTrue(shown.get(1).contains("TEST_JIRA_TOKEN is not set"), shown.toString());
    }

    @Test
    void cancellingTheQuestionDoesNothing() throws Exception {
        selection = null;
        GraphicalInterface window = window();
        SwingUtilities.invokeAndWait(window.jiraItem::doClick);
        assertTrue(jira.requests.isEmpty());
        assertTrue(shown.isEmpty());
    }
}
