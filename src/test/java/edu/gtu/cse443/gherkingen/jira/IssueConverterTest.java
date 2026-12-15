package edu.gtu.cse443.gherkingen.jira;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class IssueConverterTest {
    private static JiraIssue issue(String key, String summary, String description, String parent) {
        return new JiraIssue(key, summary, description, parent, "Story", "https://j.test/browse/" + key);
    }

    private static IssueConverter.Draft convert(JiraIssue... issues) {
        return new IssueConverter().convert(List.of(issues), "test");
    }

    @Test
    void aUserStoryKeepsItsCriteria() {
        var draft = convert(issue("SHOP-1", "Add to cart",
                "As a customer, I want to add items to the cart, so that I can buy them.\n"
                        + "h3. Acceptance Criteria\n* Given the product is in stock\n* When the customer adds it\n"
                        + "* Then the cart shows it\n", "Cart"));
        assertEquals(1, draft.stories());
        assertTrue(draft.text().contains("Feature: Cart\n"), draft.text());
        assertTrue(draft.text().contains("SHOP-1: As a customer, I want to add items to the cart, so that I can buy them.\n"
                + "Given the product is in stock\nWhen the customer adds it\nThen the cart shows it\n"), draft.text());
    }

    @Test
    void oneLineWithGivenWhenAndThenIsSplit() {
        var draft = convert(issue("SHOP-2", "As a user, I want to log in, so that I see my data.", "",
                ""));
        assertEquals(1, draft.stories());
        var split = convert(issue("SHOP-3", "x",
                "As a user, I want to log in.\nGiven I am registered, when I sign in, then I see the dashboard", ""));
        assertTrue(split.text().contains("Given I am registered\nWhen I sign in\nThen I see the dashboard\n"),
                split.text());
    }

    @Test
    void everyShallSentenceBecomesARequirementWithItsOwnId() {
        var draft = convert(issue("SHOP-4", "Login rules",
                "When the user enters a wrong password, the system shall display an error message.\n"
                        + "If the account is locked, then the system shall reject the sign-in.", ""));
        assertEquals(2, draft.rules());
        assertTrue(draft.text().contains("SHOP-4: When the user enters"), draft.text());
        assertTrue(draft.text().contains("SHOP-4.2: If the account is locked"), draft.text());
    }

    @Test
    void anIssueWithoutAStoryOrAShallSentenceIsFreeText() {
        var draft = convert(issue("SHOP-5", "Make it fast", "We need speed.", ""));
        assertEquals(1, draft.freeText());
        assertTrue(draft.text().contains("SHOP-5: Make it fast\n"), draft.text());
    }

    @Test
    void wikiMarkupAndCodeBlocksAreRemoved() {
        var draft = convert(issue("SHOP-6", "Rules",
                "{code}the system shall explode{code}\n* *When* the user opens [the page|https://x.test], "
                        + "the system shall show {{the total}}.", ""));
        assertEquals(1, draft.rules());
        assertTrue(draft.text().contains("SHOP-6: When the user opens the page, the system shall show the total."),
                draft.text());
        assertFalse(draft.text().contains("explode"), draft.text());
    }

    @Test
    void issuesAreGroupedUnderTheirEpicOrTheirProject() {
        var draft = convert(
                issue("SHOP-7", "a", "The system shall do a.", "Checkout"),
                issue("SHOP-8", "b", "The system shall do b.", "Checkout"),
                issue("PAY-1", "c", "The system shall do c.", ""));
        assertEquals(1, draft.text().split("Feature: Checkout", -1).length - 1);
        assertTrue(draft.text().contains("Feature: PAY requirements"), draft.text());
    }

    @Test
    void textThatLooksLikeTheFileFormatCannotBreakIt() {
        var draft = convert(issue("SHOP-9", "Feature: injected\n# comment", "", ""));
        assertFalse(draft.text().contains("\nFeature: injected"), draft.text());
        assertFalse(draft.text().contains("\n# comment"), draft.text());
    }
}
