package edu.gtu.cse443.gherkingen.jira;

import java.util.List;

/** Boundary to Jira; another tracker is another implementation. */
public interface JiraGateway {
    /**
     * Finds the issues of a JQL query, in the order Jira gives them.
     *
     * @throws JiraUnavailableException if Jira does not answer, refuses the login or rejects the query
     */
    List<JiraIssue> search(String jql) throws JiraUnavailableException;

    /**
     * Reads one issue.
     *
     * @throws JiraUnavailableException if the issue does not exist or cannot be read
     */
    JiraIssue issue(String key) throws JiraUnavailableException;

    /**
     * Adds a file to an issue.
     *
     * <p>Post: the issue holds a new attachment with this name and content.
     *
     * @throws JiraUnavailableException if the file cannot be attached
     */
    void attach(String key, String fileName, String content) throws JiraUnavailableException;

    /**
     * Adds a comment to an issue.
     *
     * @throws JiraUnavailableException if the comment cannot be added
     */
    void comment(String key, String text) throws JiraUnavailableException;
}
