package edu.gtu.cse443.gherkingen.generation;

import edu.gtu.cse443.gherkingen.model.Scenario;
import edu.gtu.cse443.gherkingen.model.ScenarioBuilder;

final class PositiveScenarioStrategy implements ScenarioStrategy {
    @Override
    public boolean appliesTo(ScenarioNode node) {
        return true;
    }

    @Override
    public Scenario create(ScenarioNode node) {
        ScenarioBuilder builder = ScenarioBuilder.forRequirement(node.source()).title(node.title());
        node.tags().forEach(builder::tag);
        for (var step : node.steps()) {
            builder.step(step.keyword(), step.text(), step.source());
        }
        return builder.build();
    }
}
