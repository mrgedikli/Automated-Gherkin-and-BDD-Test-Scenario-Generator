package edu.gtu.cse443.gherkingen.jira;

/**
 * One Jira issue as far as the generator needs it.
 *
 * @param key         the issue key, for example {@code SHOP-12}
 * @param summary     the title of the issue
 * @param description the description as plain text or Jira wiki text; empty if there is none
 * @param parent      the title of the epic or parent issue; empty if there is none
 * @param type        the issue type, for example "Story"
 * @param url         the address of the issue in the browser
 */
public record JiraIssue(String key, String summary, String description, String parent, String type, String url) {
    public JiraIssue {
        key = key == null ? "" : key;
        summary = summary == null ? "" : summary;
        description = description == null ? "" : description;
        parent = parent == null ? "" : parent;
        type = type == null ? "" : type;
        url = url == null ? "" : url;
    }
}
