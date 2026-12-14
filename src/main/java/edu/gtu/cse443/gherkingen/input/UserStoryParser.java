package edu.gtu.cse443.gherkingen.input;

import edu.gtu.cse443.gherkingen.input.RequirementsFileReader.RawRequirement;
import edu.gtu.cse443.gherkingen.model.AcceptanceCriterion;
import edu.gtu.cse443.gherkingen.model.StepKeyword;
import edu.gtu.cse443.gherkingen.model.UserStory;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

final class UserStoryParser implements RequirementParser {
    static final String TEMPLATE = "As a <role>, I want <goal>, so that <benefit>.";
    static final String CRITERION = "Given <context>, When <action>, Then <outcome>, with And for extra steps.";
    private static final Pattern START = Pattern.compile("(?i)^as\\s+an?\\b");
    private static final Pattern STORY = Pattern.compile(
            "(?i)^as\\s+an?\\s+(.+?)(?:\\s*,\\s*|\\s+)i\\s+want\\s+(.+)$");
    private static final Pattern BENEFIT = Pattern.compile("(?i)(?:\\s*,\\s*|\\s+)so\\s+that\\b");
    private static final Pattern STEP = Pattern.compile("^(Given|When|Then|And)(?:\\s+(.*))?$");
    private static final Pattern SHALL = Pattern.compile("(?i)\\bshall\\b");

    static boolean startsStory(String text) {
        return START.matcher(text).find();
    }

    static boolean isCriterionLine(String text) {
        return STEP.matcher(text).matches() && !SHALL.matcher(text).find();
    }

    @Override
    public UserStory parse(RawRequirement raw, List<String> tokens) {
        var header = STORY.matcher(raw.text());
        if (!header.matches()) {
            return new UserStory(raw.id(), raw.text(), raw.line(), raw.feature(), "", "", null);
        }
        String[] parts = BENEFIT.split(header.group(2), 2);
        String goal = withoutFinalPeriod(parts[0]);
        String benefit = parts.length == 2 ? withoutFinalPeriod(parts[1]) : null;
        return new UserStory(raw.id(), raw.text(), raw.line(), raw.feature(), header.group(1), goal, benefit);
    }

    private String withoutFinalPeriod(String text) {
        return text.strip().replaceFirst("\\.$", "").strip();
    }

    /** Returns an error with the offending physical line, or adds the parsed criteria. */
    String readCriteria(RawRequirement raw, UserStory story) {
        List<String> current = new ArrayList<>();
        StepKeyword previous = null;
        int criterionStart = raw.line();
        for (var line : raw.criteria()) {
            var step = STEP.matcher(line.text());
            if (!step.matches() || step.group(2) == null || step.group(2).isBlank()) {
                return "empty acceptance-criterion step on line " + line.number();
            }
            StepKeyword keyword = StepKeyword.fromText(step.group(1)).orElseThrow();
            if (!current.isEmpty() && (keyword == StepKeyword.GIVEN
                    || keyword == StepKeyword.WHEN && previous == StepKeyword.THEN)) {
                if (previous != StepKeyword.THEN) {
                    return "acceptance criterion on line " + criterionStart + " has no Then step";
                }
                story.addAcceptanceCriterion(new AcceptanceCriterion(current));
                current = new ArrayList<>();
                previous = null;
            }
            if (current.isEmpty()) {
                criterionStart = line.number();
            }
            if (keyword == StepKeyword.AND && previous == null) {
                return "acceptance criterion cannot start with And on line " + line.number();
            }
            current.add(step.group(1) + " " + step.group(2).strip());
            if (keyword != StepKeyword.AND) {
                previous = keyword;
            }
        }
        if (!current.isEmpty()) {
            if (previous != StepKeyword.THEN) {
                return "acceptance criterion on line " + criterionStart + " has no Then step";
            }
            story.addAcceptanceCriterion(new AcceptanceCriterion(current));
        }
        return null;
    }
}
