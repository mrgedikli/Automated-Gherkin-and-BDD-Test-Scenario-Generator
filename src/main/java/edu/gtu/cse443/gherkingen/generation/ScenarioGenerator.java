package edu.gtu.cse443.gherkingen.generation;

import java.util.ArrayList;
import java.util.List;
import edu.gtu.cse443.gherkingen.model.Feature;
import edu.gtu.cse443.gherkingen.model.Requirement;
import edu.gtu.cse443.gherkingen.model.Scenario;

/** Turns each requirement into a syntax tree and lets the strategies build scenarios from it. */
public final class ScenarioGenerator {
    private final RequirementAdapterFactory adapters = new RequirementAdapterFactory();

    public List<Feature> generate(List<? extends Requirement> requirements) {
        return generate(requirements, false);
    }

    public List<Feature> generate(List<? extends Requirement> requirements, boolean includeNegative) {
        return generate(requirements, includeNegative, false);
    }

    public List<Feature> generate(List<? extends Requirement> requirements, boolean includeNegative,
                                  boolean includeBoundary) {
        List<ScenarioStrategy> strategies = new ArrayList<>();
        strategies.add(new PositiveScenarioStrategy());
        if (includeNegative) {
            strategies.add(new NegativeScenarioStrategy());
        }
        if (includeBoundary) {
            strategies.add(new BoundaryScenarioStrategy());
        }
        FeatureAssembler assembler = new FeatureAssembler();
        for (Requirement requirement : requirements) {
            FeatureNode tree = adapters.adapterFor(requirement).toSyntaxTree();
            List<Scenario> scenarios = new ArrayList<>();
            for (ScenarioNode node : tree.scenarios()) {
                for (ScenarioStrategy strategy : strategies) {
                    if (strategy.appliesTo(node)) scenarios.add(strategy.create(node));
                }
            }
            assembler.add(requirement, tree, scenarios);
            requirement.markTranslated();
        }
        return assembler.features();
    }
}
