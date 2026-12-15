package edu.gtu.cse443.gherkingen.control;

import edu.gtu.cse443.gherkingen.jira.IssueConverter;
import edu.gtu.cse443.gherkingen.jira.JiraGateway;
import edu.gtu.cse443.gherkingen.jira.JiraIssue;
import edu.gtu.cse443.gherkingen.jira.JiraUnavailableException;
import edu.gtu.cse443.gherkingen.output.SafeFileWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Facade for the Jira connection: requirements come in from issues, feature files go back to an issue. */
public final class JiraControl {
    private final JiraGateway gateway;
    private final Consumer<String> log;

    public JiraControl(JiraGateway gateway, Consumer<String> log) {
        this.gateway = gateway;
        this.log = log;
    }

    /**
     * Reads issues, by key or by query, and turns them into the text of a requirements file.
     *
     * <p>Pre: exactly one of {@code keys} and {@code jql} is given.<br>
     * Post: nothing is written to disk and nothing is changed in Jira.
     *
     * @throws JiraUnavailableException if Jira cannot be read
     * @throws IllegalArgumentException if both or neither are given, or the result holds no issue
     */
    public IssueConverter.Draft importIssues(List<String> keys, String jql) throws JiraUnavailableException {
        boolean byKeys = keys != null && !keys.isEmpty();
        boolean byQuery = jql != null && !jql.isBlank();
        if (byKeys == byQuery) throw new IllegalArgumentException("give either issue keys or a JQL query");
        List<JiraIssue> issues = new ArrayList<>();
        if (byKeys) {
            for (String key : keys) {
                log.accept("reading " + key);
                issues.add(gateway.issue(key.strip().toUpperCase(java.util.Locale.ROOT)));
            }
        } else {
            log.accept("searching " + jql);
            issues.addAll(gateway.search(jql.strip()));
        }
        if (issues.isEmpty()) throw new IllegalArgumentException("Jira finds no issue for this query");
        return new IssueConverter().convert(issues, byKeys ? String.join(", ", keys) : jql.strip());
    }

    /** Writes the requirements file of an import; the caller asks before an existing file is replaced. */
    public void save(IssueConverter.Draft draft, Path path) throws IOException {
        new SafeFileWriter().write(path, draft.text());
    }

    /**
     * Attaches feature files to an issue and adds one comment that lists them.
     *
     * <p>Pre: every file exists and the user agreed to the upload.<br>
     * Post: Jira holds every file as an attachment of the issue; on a failure the files before it stay
     * attached and no comment is added.
     *
     * @throws IOException                if a file cannot be read
     * @throws JiraUnavailableException   if Jira refuses an attachment or the comment
     */
    public int publish(String key, List<Path> files, boolean comment) throws IOException, JiraUnavailableException {
        List<String> names = new ArrayList<>();
        int scenarios = 0;
        for (Path file : files) {
            String content = Files.readString(file);
            String name = file.getFileName().toString();
            log.accept("attaching " + name + " to " + key);
            gateway.attach(key, name, content);
            names.add(name);
            scenarios += (int) content.lines().filter(line -> line.strip().matches("(Scenario|Scenario Outline):.*")).count();
        }
        if (comment) {
            gateway.comment(key, "Test scenarios were generated from this issue and attached: "
                    + String.join(", ", names) + " (" + scenarios + " scenarios).");
        }
        return names.size();
    }
}
