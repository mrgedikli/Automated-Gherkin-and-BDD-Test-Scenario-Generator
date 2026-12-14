package edu.gtu.cse443.gherkingen.generation;

import edu.gtu.cse443.gherkingen.model.Feature;
import edu.gtu.cse443.gherkingen.model.GenerationSession;
import edu.gtu.cse443.gherkingen.model.Requirement;
import edu.gtu.cse443.gherkingen.model.RequirementStatus;
import edu.gtu.cse443.gherkingen.model.Scenario;
import java.util.ArrayList;
import java.util.List;

/** Turns each requirement into a syntax tree and lets the strategies build scenarios from it. */
public final class ScenarioGenerator {
    private final RequirementAdapterFactory adapters = new RequirementAdapterFactory();

    public List<Feature> generate(List<? extends Requirement> requirements) {
        return generate(requirements, false, false);
    }

    public List<Feature> generate(List<? extends Requirement> requirements, GenerationSession session) {
        return generate(requirements, session.negativeScenariosEnabled(), session.boundaryScenariosEnabled());
    }

    private List<Feature> generate(List<? extends Requirement> requirements, boolean includeNegative,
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
            // A normalized free-text requirement keeps the state NORMALIZED.
            if (requirement.status() == RequirementStatus.VALID) requirement.markTranslated();
        }
        return assembler.features();
    }
}
