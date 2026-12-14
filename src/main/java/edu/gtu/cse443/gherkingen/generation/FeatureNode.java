package edu.gtu.cse443.gherkingen.generation;

import java.util.List;

record FeatureNode(String name, String description, List<ScenarioNode> scenarios) implements SyntaxNode {
    FeatureNode {
        scenarios = List.copyOf(scenarios);
    }

    @Override
    public List<SyntaxNode> children() {
        return List.copyOf(scenarios);
    }
}
