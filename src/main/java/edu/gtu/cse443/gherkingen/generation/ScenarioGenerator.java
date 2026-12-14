package edu.gtu.cse443.gherkingen.generation;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import edu.gtu.cse443.gherkingen.model.Feature;
import edu.gtu.cse443.gherkingen.model.Requirement;
import edu.gtu.cse443.gherkingen.model.Scenario;
import edu.gtu.cse443.gherkingen.model.ValidationError;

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
        return generate(requirements, includeNegative, includeBoundary, warning -> {});
    }

    /** Findings that only show up during generation are passed to {@code warnings}. */
    public List<Feature> generate(List<? extends Requirement> requirements, boolean includeNegative,
                                  boolean includeBoundary, Consumer<ValidationError> warnings) {
        List<ScenarioStrategy> strategies = new ArrayList<>();
        strategies.add(new PositiveScenarioStrategy());
        if (includeNegative) {
            strategies.add(new NegativeScenarioStrategy());
        }
        BoundaryScenarioStrategy boundary = new BoundaryScenarioStrategy();
        if (includeBoundary) {
            strategies.add(boundary);
        }
        FeatureAssembler assembler = new FeatureAssembler();
        for (Requirement requirement : requirements) {
            FeatureNode tree = adapters.adapterFor(requirement).toSyntaxTree();
            List<Scenario> scenarios = new ArrayList<>();
            for (ScenarioNode node : tree.scenarios()) {
                if (includeBoundary) boundary.warning(node).ifPresent(warnings);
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
