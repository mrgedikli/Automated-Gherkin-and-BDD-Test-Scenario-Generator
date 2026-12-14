package edu.gtu.cse443.gherkingen.generation;

import java.util.List;
import edu.gtu.cse443.gherkingen.model.Requirement;

record ScenarioNode(Requirement source, String title, List<String> tags, List<StepNode> steps)
        implements SyntaxNode {
    ScenarioNode {
        tags = List.copyOf(tags);
        steps = List.copyOf(steps);
    }

    @Override
    public List<SyntaxNode> children() {
        return List.copyOf(steps);
    }
}
