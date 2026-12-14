package edu.gtu.cse443.gherkingen.generation;

import edu.gtu.cse443.gherkingen.model.AcceptanceCriterion;
import edu.gtu.cse443.gherkingen.model.StepKeyword;
import edu.gtu.cse443.gherkingen.model.UserStory;

import java.util.ArrayList;
import java.util.List;

record UserStoryAdapter(UserStory story) implements RequirementAdapter {
    @Override
    public FeatureNode toSyntaxTree() {
        // "I want to pay" is an action; "I want a dashboard" names a thing.
        boolean action = story.goal().matches("(?i)to\\s+.+");
        String goal = story.goal().replaceFirst("(?i)^to\\s+", "");
        String title = capitalized(goal);
        List<ScenarioNode> scenarios = story.acceptanceCriteria().stream()
                .map(criterion -> fromCriterion(criterion, title)).toList();
        if (scenarios.isEmpty()) {
            var when = new StepNode(StepKeyword.WHEN, "the " + story.role() + (action ? " tries to " : " requests ") + goal, null);
            var then = new StepNode(StepKeyword.THEN,
                    story.benefit().orElse("the " + story.role() + (action ? " can " : " gets ") + goal), null);
            scenarios = List.of(new ScenarioNode(story, title, List.of(), List.of(when, then)));
        }
        return new FeatureNode(title, story.text(), scenarios);
    }

    private ScenarioNode fromCriterion(AcceptanceCriterion criterion, String defaultTitle) {
        List<StepNode> steps = new ArrayList<>();
        StepKeyword previous = null;
        for (String line : criterion.stepTexts()) {
            int separator = line.indexOf(' ');
            StepKeyword keyword = StepKeyword.fromText(line.substring(0, separator)).orElseThrow();
            if (keyword == StepKeyword.AND) {
                keyword = previous;
            }
            steps.add(new StepNode(keyword, line.substring(separator + 1), null));
            previous = keyword;
        }
        String title = steps.stream()
                .filter(step -> step.keyword() == StepKeyword.WHEN)
                .findFirst().map(step -> capitalized(step.text())).orElse(defaultTitle);
        return new ScenarioNode(story, title, List.of(), List.copyOf(steps));
    }

    private String capitalized(String text) {
        return Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }
}
