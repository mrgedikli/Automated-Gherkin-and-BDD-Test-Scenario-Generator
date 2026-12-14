package edu.gtu.cse443.gherkingen.generation;

import edu.gtu.cse443.gherkingen.model.*;
import java.util.ArrayList;
import java.util.List;

record EarsRequirementAdapter(EarsRequirement requirement, List<String> tags) implements RequirementAdapter {
    EarsRequirementAdapter(EarsRequirement requirement) {
        this(requirement, List.of());
    }

    @Override
    public FeatureNode toSyntaxTree() {
        List<StepNode> steps = new ArrayList<>();
        if (requirement.isUbiquitous()) {
            steps.add(new StepNode(StepKeyword.GIVEN, "the system is running", null));
        }
        for (Clause clause : requirement.clauses()) {
            StepKeyword keyword = clause.kind().stepKeyword();
            String text = clause.kind().isResponse()
                    ? ResponsePhraser.toPresentTense(requirement.subject(), clause.text()) : clause.text();
            steps.add(new StepNode(keyword, text, clause));
        }
        String phrase = steps.stream().filter(step -> step.keyword() == StepKeyword.WHEN)
                .findFirst().orElseGet(() -> steps.stream().filter(step -> step.keyword() == StepKeyword.THEN)
                        .findFirst().orElseThrow()).text();
        String title = Character.toUpperCase(phrase.charAt(0)) + phrase.substring(1);
        var scenario = new ScenarioNode(requirement, title, tags, List.copyOf(steps));
        return new FeatureNode(requirement.featureName().orElseThrow(), "", List.of(scenario));
    }
}
