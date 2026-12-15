package edu.gtu.cse443.gherkingen.jira;

/** Jira gave no usable answer. The message never contains the token or the text that was sent. */
public final class JiraUnavailableException extends Exception {
    public JiraUnavailableException(String message) {
        super(message);
    }
}
