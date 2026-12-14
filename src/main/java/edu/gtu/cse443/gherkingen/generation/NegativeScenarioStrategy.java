package edu.gtu.cse443.gherkingen.generation;

import edu.gtu.cse443.gherkingen.generation.RequirementAdapter.ScenarioNode;
import edu.gtu.cse443.gherkingen.generation.RequirementAdapter.StepNode;
import edu.gtu.cse443.gherkingen.model.ClauseKind;
import edu.gtu.cse443.gherkingen.model.EarsRequirement;
import edu.gtu.cse443.gherkingen.model.Scenario;
import edu.gtu.cse443.gherkingen.model.ScenarioBuilder;
import edu.gtu.cse443.gherkingen.model.ScenarioKind;
import edu.gtu.cse443.gherkingen.model.StepKeyword;

import java.util.List;
import java.util.stream.Collectors;

/** Adds one scenario in which the EARS trigger or optional-feature condition is unmet (FR-28). */
final class NegativeScenarioStrategy implements ScenarioStrategy {
    @Override
    public boolean appliesTo(ScenarioNode node) {
        return node.source() instanceof EarsRequirement && node.steps().stream()
                .anyMatch(step -> isTrigger(step) || isOptionalCondition(step));
    }

    @Override
    public Scenario create(ScenarioNode node) {
        EarsRequirement requirement = (EarsRequirement) node.source();
        List<StepNode> conditions = node.steps().stream().filter(this::isTrigger).toList();
        if (conditions.isEmpty()) {
            conditions = node.steps().stream().filter(this::isOptionalCondition).toList();
        }
        StepNode firstCondition = conditions.get(0);
        ScenarioBuilder builder = ScenarioBuilder.forRequirement(requirement)
                .title(node.title() + " - negative").kind(ScenarioKind.NEGATIVE);
        for (StepNode step : node.steps()) {
            if (step == firstCondition) {
                builder.step(firstCondition.keyword(), unmetCondition(conditions), firstCondition.source());
            } else if (step.keyword() == StepKeyword.THEN) {
                builder.step(StepKeyword.THEN,
                        ResponsePhraser.negate(requirement.subject(), step.source().text()), step.source());
            } else if (!conditions.contains(step)) {
                builder.step(step.keyword(), step.text(), step.source());
            }
        }
        return builder.build();
    }

    private boolean isTrigger(StepNode step) {
        return isClause(step, ClauseKind.WHEN) || isClause(step, ClauseKind.IF);
    }

    private boolean isOptionalCondition(StepNode step) {
        return isClause(step, ClauseKind.WHERE);
    }

    private boolean isClause(StepNode step, ClauseKind kind) {
        return step.source() != null && step.source().kind() == kind;
    }

    private String unmetCondition(List<StepNode> conditions) {
        String quoted = conditions.stream().map(StepNode::text)
                .map(text -> "\"" + text.replace("\\", "\\\\").replace("\"", "\\\"") + "\"")
                .collect(Collectors.joining(" and "));
        return conditions.size() == 1
                ? "the condition " + quoted + " is not met"
                : "at least one of the conditions " + quoted + " is not met";
    }
}
