package edu.gtu.cse443.gherkingen.jira;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Turns Jira issues into the requirements file that the generator reads. An issue gives
 * <ul>
 *   <li>a user story ("As a ..., I want ...") with the Given/When/Then lines under it as criteria,</li>
 *   <li>one EARS requirement for each sentence with "shall",</li>
 *   <li>or, when it holds neither, its title as free text, which the validation then reports
 *       (or the LLM Service rewrites).</li>
 * </ul>
 * The first requirement of an issue keeps the issue key as its ID; the next ones are KEY.2, KEY.3, ...
 */
public final class IssueConverter {
    /** The file text and what it holds. */
    public record Draft(String text, int issues, int stories, int rules, int freeText) {}

    private static final Pattern STORY = Pattern.compile("(?i)^as\\s+an?\\s+.+?\\bi\\s+want\\b.+");
    private static final Pattern SHALL = Pattern.compile("(?i)\\bshall\\b");
    private static final Pattern STEP = Pattern.compile("(?i)^(given|when|then|and)\\b.*");
    private static final Pattern ONE_LINE = Pattern.compile(
            "(?i)^given\\s+(.+?),?\\s+when\\s+(.+?),?\\s+then\\s+(.+)$");
    private static final Pattern PROJECT = Pattern.compile("^([A-Za-z][A-Za-z0-9_]*)-\\d+$");

    /** Converts the issues in the given order. {@code source} is written into the header as a comment. */
    public Draft convert(List<JiraIssue> issues, String source) {
        StringBuilder text = new StringBuilder("# Imported from Jira: ").append(oneLine(source)).append('\n');
        String feature = null;
        int stories = 0;
        int rules = 0;
        int free = 0;
        for (JiraIssue issue : issues) {
            String title = featureTitle(issue);
            if (!title.equals(feature)) {
                text.append("\nFeature: ").append(title).append('\n');
                feature = title;
            }
            text.append("\n# ").append(issue.key());
            if (!issue.url().isEmpty()) text.append(' ').append(issue.url());
            text.append('\n');
            List<String> lines = lines(issue);
            int number = 0;
            int before = rules + stories;
            int storyAt = indexOf(lines, STORY);
            if (storyAt >= 0) {
                text.append(id(issue.key(), ++number)).append(": ").append(lines.get(storyAt)).append('\n');
                stories++;
                for (String step : criteria(lines, storyAt + 1)) text.append(step).append('\n');
            }
            for (int i = 0; i < lines.size(); i++) {
                String line = lines.get(i);
                if (i == storyAt || !SHALL.matcher(line).find()) continue;
                text.append(id(issue.key(), ++number)).append(": ").append(line).append('\n');
                rules++;
            }
            if (rules + stories == before) {
                String summary = oneLine(issue.summary());
                if (summary.isEmpty()) {
                    text.append("# no text to import\n");
                } else {
                    text.append(id(issue.key(), 1)).append(": ").append(summary).append('\n');
                    free++;
                }
            }
        }
        return new Draft(text.toString(), issues.size(), stories, rules, free);
    }

    private static String id(String key, int number) {
        return number <= 1 ? key : key + "." + number;
    }

    private static String featureTitle(JiraIssue issue) {
        String parent = oneLine(issue.parent());
        if (!parent.isEmpty()) return parent;
        Matcher project = PROJECT.matcher(issue.key());
        return (project.matches() ? project.group(1) : "Jira") + " requirements";
    }

    /** The criteria lines that follow a story; one line with Given, When and Then is split into three. */
    private static List<String> criteria(List<String> lines, int from) {
        List<String> steps = new ArrayList<>();
        for (int i = from; i < lines.size(); i++) {
            String line = lines.get(i);
            Matcher oneLine = ONE_LINE.matcher(line);
            if (oneLine.matches()) {
                steps.add("Given " + oneLine.group(1));
                steps.add("When " + oneLine.group(2));
                steps.add("Then " + oneLine.group(3));
            } else if (STEP.matcher(line).matches() && !SHALL.matcher(line).find()) {
                steps.add(capitalised(line));
            }
        }
        return steps;
    }

    private static String capitalised(String line) {
        return Character.toUpperCase(line.charAt(0)) + line.substring(1);
    }

    private static int indexOf(List<String> lines, Pattern pattern) {
        for (int i = 0; i < lines.size(); i++) {
            if (pattern.matcher(lines.get(i)).matches()) return i;
        }
        return -1;
    }

    /** The title and the description as clean lines: no wiki markup, bullets or headings. */
    static List<String> lines(JiraIssue issue) {
        List<String> lines = new ArrayList<>();
        lines.add(oneLine(issue.summary()));
        String description = issue.description().replace("\r\n", "\n").replace('\r', '\n')
                .replaceAll("(?s)\\{code[^}]*}.*?\\{code}", " ")
                .replaceAll("(?s)\\{noformat}.*?\\{noformat}", " ");
        for (String raw : description.split("\n")) {
            String line = raw.strip()
                    .replaceFirst("^h[1-6]\\.\\s*", "")
                    .replaceFirst("^(?:[*#-]+|\\d+[.)])\\s+", "")
                    .replaceAll("\\[([^|\\]]+)\\|[^\\]]*]", "$1")
                    .replaceAll("\\{\\{([^}]*)}}", "$1")
                    .replaceAll("(?<![\\w*])\\*(\\S(?:[^*]*\\S)?)\\*(?![\\w*])", "$1")
                    .replaceAll("(?<![\\w_])_(\\S(?:[^_]*\\S)?)_(?![\\w_])", "$1")
                    .strip();
            if (line.isEmpty() || line.startsWith("||") || line.startsWith("|") || line.startsWith("#")) continue;
            lines.add(line);
        }
        lines.removeIf(String::isEmpty);
        return lines;
    }

    private static String oneLine(String text) {
        return text == null ? "" : text.replaceAll("\\s+", " ").strip();
    }
}
