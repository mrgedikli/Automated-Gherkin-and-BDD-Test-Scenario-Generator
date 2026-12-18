package edu.gtu.cse443.gherkingen.gui;

import java.awt.Component;
import java.nio.file.Path;
import java.util.Optional;

/** The windows that wait for an answer; tests replace them. */
interface Dialogs {
    boolean confirm(Component parent, String title, String message, String yes, String no);

    void show(Component parent, String title, String message);

    Optional<Path> chooseInput(Component parent);

    Optional<Path> chooseDirectory(Component parent);

    Optional<Path> chooseReportFile(Component parent);

    /** The LLM settings the user wants to keep; empty if the user cancels. */
    default Optional<LlmChoice> askLlmSettings(Component parent, String endpoint, String model, String keyNote) {
        return Optional.empty();
    }

    /** The key of the issue that receives the files, for example SHOP-12; empty if the user cancels. */
    default Optional<String> askJiraIssue(Component parent) {
        return Optional.empty();
    }

    /** Issue keys or a JQL query for the Jira import; empty if the user cancels. */
    default Optional<String> askJiraSelection(Component parent) {
        return Optional.empty();
    }
}
