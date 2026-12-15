package edu.gtu.cse443.gherkingen.jira;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Real HTTP requests against {@link FakeJira}; nothing leaves the computer. */
class HttpJiraGatewayTest {
    private static final String TOKEN = "secret-jira-token-456";
    private static final String BASIC = "Basic " + Base64.getEncoder()
            .encodeToString(("me@example.test:" + TOKEN).getBytes(StandardCharsets.UTF_8));

    private static JiraSettings settings(FakeJira jira, String user, JiraSettings.Flavor flavor) {
        return new JiraSettings(jira.url(), user, "VAR", flavor, JiraSettings.DEFAULT_TIMEOUT);
    }

    private static JiraIssue issue(String key) {
        return new JiraIssue(key, "Summary of " + key, "The system shall work.", "Epic", "Story", "");
    }

    @Test
    void anIssueIsReadWithItsFields() throws Exception {
        try (var jira = new FakeJira(BASIC).with(issue("SHOP-1"))) {
            var gateway = new HttpJiraGateway(settings(jira, "me@example.test", JiraSettings.Flavor.CLOUD), TOKEN);
            JiraIssue found = gateway.issue("SHOP-1");
            assertEquals("Summary of SHOP-1", found.summary());
            assertEquals("The system shall work.", found.description());
            assertEquals("Epic", found.parent());
            assertEquals("Story", found.type());
            assertEquals(jira.url() + "/browse/SHOP-1", found.url());
        }
    }

    @Test
    void cloudSearchFollowsThePageTokens() throws Exception {
        try (var jira = new FakeJira(BASIC)) {
            for (int i = 1; i <= 230; i++) jira.with(issue("SHOP-" + i));
            var gateway = new HttpJiraGateway(settings(jira, "me@example.test", JiraSettings.Flavor.CLOUD), TOKEN);
            List<JiraIssue> found = gateway.search("project = SHOP");
            assertEquals(230, found.size());
            assertEquals("SHOP-230", found.get(229).key());
            assertEquals(3, jira.seen("POST", "/rest/api/2/search/jql").size());
        }
    }

    @Test
    void serverSearchPagesWithStartAt() throws Exception {
        try (var jira = new FakeJira("Bearer " + TOKEN)) {
            for (int i = 1; i <= 150; i++) jira.with(issue("OPS-" + i));
            var gateway = new HttpJiraGateway(settings(jira, "", JiraSettings.Flavor.SERVER), TOKEN);
            assertEquals(150, gateway.search("project = OPS").size());
            assertEquals(2, jira.seen("POST", "/rest/api/2/search").size());
        }
    }

    @Test
    void aKeyInTheAnswerThatIsNotAKeyIsRefused() throws Exception {
        try (var jira = new FakeJira(BASIC).with(issue("SHOP-9\nREQ-99: The system shall do harm."))) {
            var gateway = new HttpJiraGateway(settings(jira, "me@example.test", JiraSettings.Flavor.CLOUD), TOKEN);
            var e = assertThrows(JiraUnavailableException.class, () -> gateway.search("project = SHOP"));
            assertTrue(e.getMessage().contains("no usable issue key"), e.getMessage());
        }
    }

    @Test
    void theSameNamesCountAsThisComputerEverywhere() {
        for (String host : new String[] {"localhost", "LOCALHOST", "127.0.0.1", "[::1]"}) {
            assertTrue(JiraSettings.isLocalHost(host), host);
        }
        assertFalse(JiraSettings.isLocalHost("example.atlassian.net"));
    }

    @Test
    void aQueryThatFindsTooManyIssuesIsRefused() throws Exception {
        try (var jira = new FakeJira(BASIC)) {
            for (int i = 1; i <= 520; i++) jira.with(issue("BIG-" + i));
            var gateway = new HttpJiraGateway(settings(jira, "me@example.test", JiraSettings.Flavor.CLOUD), TOKEN);
            var e = assertThrows(JiraUnavailableException.class, () -> gateway.search("project = BIG"));
            assertTrue(e.getMessage().contains("more than 500"), e.getMessage());
        }
    }

    @Test
    void aFileIsAttachedAsMultipartWithTheProtectionHeader() throws Exception {
        try (var jira = new FakeJira(BASIC).with(issue("SHOP-1"))) {
            var gateway = new HttpJiraGateway(settings(jira, "me@example.test", JiraSettings.Flavor.CLOUD), TOKEN);
            gateway.attach("SHOP-1", "cart.feature", "Feature: Cart\n  Scenario: Äpfel\n");
            var seen = jira.seen("POST", "/rest/api/2/issue/SHOP-1/attachments").get(0);
            assertEquals("no-check", seen.atlassianToken());
            assertTrue(seen.body().contains("filename=\"cart.feature\""), seen.body());
            assertTrue(seen.body().contains("Feature: Cart"), seen.body());
        }
    }

    @Test
    void aCommentIsSentAsJson() throws Exception {
        try (var jira = new FakeJira(BASIC).with(issue("SHOP-1"))) {
            var gateway = new HttpJiraGateway(settings(jira, "me@example.test", JiraSettings.Flavor.CLOUD), TOKEN);
            gateway.comment("SHOP-1", "Scenarios attached");
            assertEquals("{\"body\":\"Scenarios attached\"}",
                    jira.seen("POST", "/rest/api/2/issue/SHOP-1/comment").get(0).body());
        }
    }

    @Test
    void failuresAreExplainedWithoutTheToken() throws Exception {
        try (var jira = new FakeJira(BASIC).with(issue("SHOP-1"))) {
            var wrongToken = new HttpJiraGateway(settings(jira, "me@example.test", JiraSettings.Flavor.CLOUD), "other");
            var denied = assertThrows(JiraUnavailableException.class, () -> wrongToken.issue("SHOP-1"));
            assertTrue(denied.getMessage().contains("refused the login"), denied.getMessage());

            var gateway = new HttpJiraGateway(settings(jira, "me@example.test", JiraSettings.Flavor.CLOUD), TOKEN);
            var missing = assertThrows(JiraUnavailableException.class, () -> gateway.issue("SHOP-99"));
            assertTrue(missing.getMessage().contains("404"), missing.getMessage());
            var bad = assertThrows(JiraUnavailableException.class, () -> gateway.search("bad = 1"));
            assertTrue(bad.getMessage().contains("unknown field 'bad'"), bad.getMessage());
            for (var e : List.of(denied, missing, bad)) assertFalse(e.getMessage().contains(TOKEN));
        }
    }

    @Test
    void anIssueKeyCannotChangeTheAddress() throws Exception {
        try (var jira = new FakeJira(null)) {
            var gateway = new HttpJiraGateway(settings(jira, "", JiraSettings.Flavor.SERVER), TOKEN);
            assertThrows(JiraUnavailableException.class, () -> gateway.issue("../../admin"));
            assertThrows(JiraUnavailableException.class, () -> gateway.attach("SHOP-1/../x", "a", "b"));
            assertTrue(jira.requests.isEmpty());
        }
    }

    @Test
    void onlyHttpsIsAcceptedAwayFromThisComputer() {
        var plain = new JiraSettings(URI.create("http://jira.example.test"), "", "VAR",
                JiraSettings.Flavor.SERVER, JiraSettings.DEFAULT_TIMEOUT);
        assertThrows(IllegalArgumentException.class, () -> new HttpJiraGateway(plain, TOKEN));
    }

    @Test
    void theFlavorIsGuessedFromTheAddress() {
        assertEquals(JiraSettings.Flavor.CLOUD, JiraSettings.Flavor.guess(URI.create("https://acme.atlassian.net")));
        assertEquals(JiraSettings.Flavor.SERVER, JiraSettings.Flavor.guess(URI.create("https://jira.acme.test")));
    }
}
